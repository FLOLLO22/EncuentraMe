package utez.edu.mx.encuentrame.modules.posts;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import utez.edu.mx.encuentrame.kernel.*;
import utez.edu.mx.encuentrame.modules.catalog.*;
import utez.edu.mx.encuentrame.modules.claims.*;
import utez.edu.mx.encuentrame.modules.moderation.ModerationLog;
import utez.edu.mx.encuentrame.modules.notifications.NotificationService;
import utez.edu.mx.encuentrame.modules.posts.PostDtos.*;
import utez.edu.mx.encuentrame.modules.users.UserRepository;
import utez.edu.mx.encuentrame.security.CurrentUser;
import utez.edu.mx.encuentrame.storage.ImageProcessor;
import utez.edu.mx.encuentrame.storage.StorageService;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PostService {
    private final PostRepository posts;
    private final CategoryRepository categories;
    private final ZoneRepository zones;
    private final UserRepository users;
    private final ClaimRepository claims;
    private final CurrentUser currentUser;
    private final ImageProcessor imageProcessor;
    private final StorageService storage;
    private final NotificationService notifications;
    private final ModerationLog moderationLog;

    @Value("${app.limits.posts-per-day}")
    private int postsPerDay;
    @Value("${app.uploads.max-per-post}")
    private int maxImages;

    // ---------- Consultas ----------

    @Transactional(readOnly = true)
    public PageResponse<PostSummary> search(String q, PostType type, Long categoryId, Long zoneId, PostStatus status,
                                            LocalDate from, LocalDate to, Integer page, Integer size) {
        if (status != null && !PostStatus.PUBLIC.contains(status)) {
            throw ApiException.badRequest("Estado no disponible en la búsqueda");
        }
        Set<PostStatus> statuses = status == null ? PostStatus.OPEN : EnumSet.of(status);
        String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase() + "%";
        return PageResponse.of(posts.searchPublic(statuses, type, categoryId, zoneId, from, to, like,
                Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"))), this::summary);
    }

    @Transactional(readOnly = true)
    public PageResponse<PostSummary> mine(Integer page, Integer size) {
        return PageResponse.of(posts.findByAuthorId(currentUser.id(),
                Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))), this::summary);
    }

    @Transactional(readOnly = true)
    public PostDetail get(Long id) {
        Post p = posts.findDetail(id).orElseThrow(() -> ApiException.notFound("Publicación no encontrada"));
        assertCanView(p);
        return detail(p);
    }

    @Transactional(readOnly = true)
    public PostImage image(Long imageId) {
        PostImage img = posts.findImage(imageId).orElseThrow(() -> ApiException.notFound("Imagen no encontrada"));
        assertCanView(img.getPost());
        return img;
    }

    // ---------- Escritura ----------

    @Transactional
    public PostDetail create(PostRequest req) {
        Long uid = currentUser.id();
        if (posts.countByAuthorIdAndCreatedAtAfter(uid, Instant.now().minus(1, ChronoUnit.DAYS)) >= postsPerDay) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Alcanzaste el límite de " + postsPerDay + " publicaciones por día");
        }
        Post p = new Post();
        p.setAuthor(users.getReferenceById(uid));
        p.setType(req.type());
        apply(p, req);
        setQuestions(p, req);
        posts.save(p);
        return detail(p);
    }

    @Transactional
    public PostDetail update(Long id, PostRequest req) {
        Post p = lockOwned(id);
        if (req.type() != p.getType()) {
            throw ApiException.badRequest("No se puede cambiar el tipo de publicación");
        }
        apply(p, req);
        List<String> current = p.getQuestions().stream().map(VerificationQuestion::getQuestion).toList();
        List<String> next = normalize(req.questions());
        if (!current.equals(next)) {
            if (claims.existsByPostId(p.getId())) {
                throw ApiException.conflict("No puedes cambiar las preguntas porque ya hay solicitudes con respuestas");
            }
            setQuestions(p, req);
        }
        return detail(p);
    }

    /** Cierre por el autor (o por moderación desde ModerationService). Cancela solicitudes activas. */
    @Transactional
    public PostDetail close(Long id, String reason) {
        Post p = posts.lockById(id).orElseThrow(() -> ApiException.notFound("Publicación no encontrada"));
        boolean author = p.getAuthor().getId().equals(currentUser.id());
        if (!author && !currentUser.canModerate()) {
            throw ApiException.notFound("Publicación no encontrada");
        }
        if (!p.getStatus().isOpen()) {
            throw ApiException.conflict("La publicación ya no está abierta");
        }
        p.setStatus(PostStatus.CLOSED);
        cancelActiveClaims(p, "La publicación fue cerrada");
        if (!author) {
            moderationLog.record("POST_CLOSED", "POST", p.getId(), reason);
            notifications.notify(p.getAuthor().getId(), "POST_CLOSED", "Moderación cerró tu publicación “" + p.getTitle() + "”", "/publicaciones/" + p.getId());
        }
        return detail(p);
    }

    @Transactional
    public PostDetail addImage(Long id, MultipartFile file) {
        Post p = lockOwned(id);
        if (p.getImages().size() >= maxImages) {
            throw ApiException.badRequest("Máximo " + maxImages + " imágenes por publicación");
        }
        ImageProcessor.Processed processed = imageProcessor.process(file);
        String key = storage.save(processed.bytes(), "jpg");
        PostImage img = new PostImage();
        img.setPost(p);
        img.setStorageKey(key);
        img.setContentType("image/jpeg");
        img.setSizeBytes(processed.bytes().length);
        img.setWidth(processed.width());
        img.setHeight(processed.height());
        img.setPosition(p.getImages().stream().mapToInt(PostImage::getPosition).max().orElse(-1) + 1);
        p.getImages().add(img);
        posts.flush();
        return detail(p);
    }

    @Transactional
    public PostDetail removeImage(Long id, Long imageId) {
        Post p = lockOwned(id);
        PostImage img = p.getImages().stream().filter(i -> i.getId().equals(imageId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Imagen no encontrada"));
        p.getImages().remove(img);
        posts.flush();
        storage.delete(img.getStorageKey());
        return detail(p);
    }

    // ---------- Auxiliares compartidos ----------

    /** Recalcula PUBLISHED/IN_REVIEW según existan solicitudes activas. */
    public void refreshStatus(Post p) {
        if (!p.getStatus().isOpen()) {
            return;
        }
        boolean active = claims.countByPostIdAndStatusIn(p.getId(), ClaimStatus.ACTIVE) > 0;
        p.setStatus(active ? PostStatus.IN_REVIEW : PostStatus.PUBLISHED);
    }

    public void cancelActiveClaims(Post p, String note) {
        for (Claim c : claims.findByPostIdAndStatusIn(p.getId(), ClaimStatus.ACTIVE)) {
            c.setStatus(ClaimStatus.CANCELLED);
            c.setDecidedAt(Instant.now());
            c.setDecidedBy(users.getReferenceById(currentUser.id()));
            c.setDecisionNote(note);
            notifications.notify(c.getClaimant().getId(), "CLAIM_CANCELLED",
                    "Tu solicitud sobre “" + p.getTitle() + "” se canceló: " + note, "/solicitudes/" + c.getId());
        }
    }

    public void assertCanView(Post p) {
        if (p.isPubliclyVisible() || currentUser.canModerate() || p.getAuthor().getId().equals(currentUser.id())) {
            return;
        }
        // Quien tiene o tuvo una solicitud puede seguir viendo el anuncio para dar seguimiento.
        if (claims.existsByPostIdAndClaimantIdAndStatusIn(p.getId(), currentUser.id(), EnumSet.allOf(ClaimStatus.class))
                && p.getStatus() != PostStatus.REMOVED) {
            return;
        }
        throw ApiException.notFound("Publicación no encontrada");
    }

    private Post lockOwned(Long id) {
        Post p = posts.lockById(id).orElseThrow(() -> ApiException.notFound("Publicación no encontrada"));
        if (!p.getAuthor().getId().equals(currentUser.id())) {
            throw ApiException.notFound("Publicación no encontrada");
        }
        if (!p.getStatus().isOpen()) {
            throw ApiException.conflict("Solo puedes editar publicaciones abiertas");
        }
        return p;
    }

    private void apply(Post p, PostRequest req) {
        p.setTitle(req.title().trim());
        p.setDescription(req.description().trim());
        p.setPrivateDetails(req.privateDetails() == null || req.privateDetails().isBlank() ? null : req.privateDetails().trim());
        if (req.incidentDate().isBefore(LocalDate.now().minusYears(1))) {
            throw ApiException.badRequest("La fecha no puede ser de hace más de un año");
        }
        p.setIncidentDate(req.incidentDate());
        Category c = categories.findById(req.categoryId()).filter(Category::isActive)
                .orElseThrow(() -> ApiException.badRequest("La categoría no existe o está inactiva"));
        Zone z = zones.findById(req.zoneId()).filter(Zone::isActive)
                .orElseThrow(() -> ApiException.badRequest("La zona no existe o está inactiva"));
        p.setCategory(c);
        p.setZone(z);
    }

    private void setQuestions(Post p, PostRequest req) {
        List<String> qs = normalize(req.questions());
        if (p.getType() == PostType.LOST && !qs.isEmpty()) {
            throw ApiException.badRequest("Las preguntas de verificación solo aplican a objetos encontrados");
        }
        p.getQuestions().clear();
        for (int i = 0; i < qs.size(); i++) {
            VerificationQuestion vq = new VerificationQuestion();
            vq.setPost(p);
            vq.setQuestion(qs.get(i));
            vq.setPosition(i);
            p.getQuestions().add(vq);
        }
    }

    private static List<String> normalize(List<String> qs) {
        return qs == null ? List.of() : qs.stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    PostSummary summary(Post p) {
        String excerpt = p.getDescription().length() > 160 ? p.getDescription().substring(0, 157) + "…" : p.getDescription();
        Long cover = p.getImages().isEmpty() ? null : p.getImages().getFirst().getId();
        return new PostSummary(p.getId(), p.getType(), p.getTitle(), excerpt,
                new Option(p.getCategory().getId(), p.getCategory().getName()), new Option(p.getZone().getId(), p.getZone().getName()),
                p.getIncidentDate(), p.getStatus(), p.getAuthor().publicName(), cover, p.getCreatedAt());
    }

    private PostDetail detail(Post p) {
        Long uid = currentUser.id();
        boolean mine = p.getAuthor().getId().equals(uid);
        boolean mod = currentUser.canModerate();
        boolean privileged = mine || mod;
        Long myClaimId = mine ? null : claims.findFirstByPostIdAndClaimantIdAndStatusIn(p.getId(), uid, ClaimStatus.ACTIVE)
                .map(Claim::getId).orElse(null);
        boolean canClaim = !mine && myClaimId == null && p.getStatus().isOpen() && !p.isHidden()
                && !claims.existsByPostIdAndStatus(p.getId(), ClaimStatus.ACCEPTED);
        return new PostDetail(p.getId(), p.getType(), p.getTitle(), p.getDescription(),
                privileged ? p.getPrivateDetails() : null,
                new Option(p.getCategory().getId(), p.getCategory().getName()), new Option(p.getZone().getId(), p.getZone().getName()),
                p.getIncidentDate(), p.getStatus(), p.isHidden(), p.getAuthor().publicName(), mine, mod, canClaim, myClaimId,
                privileged ? claims.countByPostIdAndStatusIn(p.getId(), EnumSet.allOf(ClaimStatus.class)) : null,
                p.getImages().stream().map(i -> new ImageRef(i.getId(), i.getWidth(), i.getHeight())).toList(),
                p.getQuestions().stream().map(q -> new QuestionRef(q.getId(), q.getQuestion())).toList(),
                p.getCreatedAt(), p.getResolvedAt());
    }
}
