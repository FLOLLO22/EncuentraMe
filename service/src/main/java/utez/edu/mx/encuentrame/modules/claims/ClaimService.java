package utez.edu.mx.encuentrame.modules.claims;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utez.edu.mx.encuentrame.kernel.*;
import utez.edu.mx.encuentrame.modules.claims.ClaimDtos.*;
import utez.edu.mx.encuentrame.modules.moderation.ModerationLog;
import utez.edu.mx.encuentrame.modules.notifications.NotificationService;
import utez.edu.mx.encuentrame.modules.posts.*;
import utez.edu.mx.encuentrame.modules.users.User;
import utez.edu.mx.encuentrame.modules.users.UserRepository;
import utez.edu.mx.encuentrame.security.CurrentUser;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Flujo de recuperación. Todas las transiciones bloquean la fila del anuncio para que dos personas
 * no acepten solicitudes distintas al mismo tiempo.
 */
@Service
@RequiredArgsConstructor
public class ClaimService {
    private final ClaimRepository claims;
    private final ClaimMessageRepository messages;
    private final PostRepository posts;
    private final PostService postService;
    private final UserRepository users;
    private final CurrentUser currentUser;
    private final NotificationService notifications;
    private final ModerationLog moderationLog;

    @Value("${app.limits.claims-per-day}")
    private int claimsPerDay;

    private enum Party { CLAIMANT, AUTHOR, MODERATOR }

    @Transactional
    public ClaimDetail create(Long postId, ClaimRequest req) {
        Long uid = currentUser.id();
        Post p = posts.lockById(postId).orElseThrow(() -> ApiException.notFound("Publicación no encontrada"));
        if (!p.isPubliclyVisible()) {
            throw ApiException.notFound("Publicación no encontrada");
        }
        if (p.getAuthor().getId().equals(uid)) {
            throw ApiException.badRequest("No puedes enviar una solicitud a tu propia publicación");
        }
        if (!p.getStatus().isOpen()) {
            throw ApiException.conflict("Esta publicación ya no recibe solicitudes");
        }
        if (claims.existsByPostIdAndClaimantIdAndStatusIn(postId, uid, ClaimStatus.ACTIVE)) {
            throw ApiException.conflict("Ya tienes una solicitud activa para esta publicación");
        }
        if (claims.existsByPostIdAndStatus(postId, ClaimStatus.ACCEPTED)) {
            throw ApiException.conflict("Ya hay una solicitud aceptada para esta publicación");
        }
        if (claims.countByClaimantIdAndCreatedAtAfter(uid, Instant.now().minus(1, ChronoUnit.DAYS)) >= claimsPerDay) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Alcanzaste el límite de solicitudes por día");
        }

        Claim c = new Claim();
        c.setPost(p);
        c.setClaimant(users.getReferenceById(uid));
        c.setStatement(req.statement().trim());

        Map<Long, VerificationQuestion> questions = p.getQuestions().stream()
                .collect(Collectors.toMap(VerificationQuestion::getId, Function.identity()));
        Map<Long, String> answers = new HashMap<>();
        if (req.answers() != null) {
            req.answers().forEach(a -> answers.put(a.questionId(), a.answer().trim()));
        }
        if (!answers.keySet().equals(questions.keySet())) {
            throw ApiException.badRequest("Responde todas las preguntas de verificación");
        }
        p.getQuestions().forEach(q -> {
            ClaimAnswer a = new ClaimAnswer();
            a.setClaim(c);
            a.setQuestion(q);
            a.setAnswer(answers.get(q.getId()));
            c.getAnswers().add(a);
        });
        claims.save(c);
        postService.refreshStatus(p);
        notifications.notify(p.getAuthor().getId(), "CLAIM_CREATED",
                "Recibiste una solicitud sobre “" + p.getTitle() + "”", "/solicitudes/" + c.getId());
        return detail(c);
    }

    @Transactional(readOnly = true)
    public ClaimDetail get(Long id) {
        Claim c = find(id);
        party(c);
        return detail(c);
    }

    @Transactional(readOnly = true)
    public List<ClaimSummary> forPost(Long postId) {
        Post p = posts.findDetail(postId).orElseThrow(() -> ApiException.notFound("Publicación no encontrada"));
        if (!p.getAuthor().getId().equals(currentUser.id()) && !currentUser.canModerate()) {
            throw ApiException.notFound("Publicación no encontrada");
        }
        return claims.findByPostIdOrderByCreatedAtDesc(postId).stream().map(c -> summary(c, p)).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<ClaimSummary> mine(Integer page, Integer size) {
        return PageResponse.of(claims.findByClaimantId(currentUser.id(),
                Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))), c -> summary(c, c.getPost()));
    }

    @Transactional
    public ClaimDetail accept(Long id, String note) {
        Claim c = find(id);
        Post p = lockPost(c);
        Party party = requireDecider(c);
        requireStatus(c, ClaimStatus.PENDING);
        if (!p.getStatus().isOpen()) {
            throw ApiException.conflict("La publicación ya no está abierta");
        }
        if (claims.existsByPostIdAndStatus(p.getId(), ClaimStatus.ACCEPTED)) {
            throw ApiException.conflict("Ya hay otra solicitud aceptada para esta publicación");
        }
        decide(c, ClaimStatus.ACCEPTED, note);
        postService.refreshStatus(p);
        logIfModerator(party, "CLAIM_ACCEPTED", c, note);
        notifications.notify(c.getClaimant().getId(), "CLAIM_ACCEPTED",
                "Tu solicitud sobre “" + p.getTitle() + "” fue aceptada. Coordina la entrega por mensajes.", "/solicitudes/" + c.getId());
        return detail(c);
    }

    @Transactional
    public ClaimDetail reject(Long id, String note) {
        Claim c = find(id);
        Post p = lockPost(c);
        Party party = requireDecider(c);
        requireStatus(c, ClaimStatus.PENDING);
        decide(c, ClaimStatus.REJECTED, note);
        postService.refreshStatus(p);
        logIfModerator(party, "CLAIM_REJECTED", c, note);
        notifications.notify(c.getClaimant().getId(), "CLAIM_REJECTED",
                "Tu solicitud sobre “" + p.getTitle() + "” no fue aceptada", "/solicitudes/" + c.getId());
        return detail(c);
    }

    @Transactional
    public ClaimDetail cancel(Long id, String note) {
        Claim c = find(id);
        Post p = lockPost(c);
        Party party = requireDecider(c);
        requireStatus(c, ClaimStatus.ACCEPTED);
        decide(c, ClaimStatus.CANCELLED, note);
        postService.refreshStatus(p);
        logIfModerator(party, "CLAIM_CANCELLED", c, note);
        notifications.notify(c.getClaimant().getId(), "CLAIM_CANCELLED",
                "La solicitud aceptada sobre “" + p.getTitle() + "” fue cancelada", "/solicitudes/" + c.getId());
        return detail(c);
    }

    /** Confirma la devolución: la solicitud queda COMPLETED, el anuncio RESOLVED y las demás pendientes se rechazan. */
    @Transactional
    public ClaimDetail complete(Long id, String note) {
        Claim c = find(id);
        Post p = lockPost(c);
        Party party = requireDecider(c);
        requireStatus(c, ClaimStatus.ACCEPTED);
        decide(c, ClaimStatus.COMPLETED, note);
        for (Claim other : claims.findByPostIdAndStatusIn(p.getId(), EnumSet.of(ClaimStatus.PENDING))) {
            decide(other, ClaimStatus.REJECTED, "El objeto ya fue entregado a otra persona");
            notifications.notify(other.getClaimant().getId(), "CLAIM_REJECTED",
                    "La publicación “" + p.getTitle() + "” se resolvió con otra solicitud", "/solicitudes/" + other.getId());
        }
        p.setStatus(PostStatus.RESOLVED);
        p.setResolvedAt(Instant.now());
        logIfModerator(party, "POST_RESOLVED", c, note);
        notifications.notify(c.getClaimant().getId(), "POST_RESOLVED",
                "Se registró la entrega de “" + p.getTitle() + "”. ¡Gracias por usar EncuentraMe!", "/solicitudes/" + c.getId());
        if (party == Party.MODERATOR) {
            notifications.notify(p.getAuthor().getId(), "POST_RESOLVED",
                    "Moderación marcó como resuelta “" + p.getTitle() + "”", "/publicaciones/" + p.getId());
        }
        return detail(c);
    }

    @Transactional
    public ClaimDetail withdraw(Long id) {
        Claim c = find(id);
        Post p = lockPost(c);
        if (party(c) != Party.CLAIMANT) {
            throw ApiException.forbidden("Solo quien envió la solicitud puede retirarla");
        }
        if (!ClaimStatus.ACTIVE.contains(c.getStatus())) {
            throw ApiException.conflict("La solicitud ya no está activa");
        }
        c.setStatus(ClaimStatus.WITHDRAWN);
        c.setDecidedAt(Instant.now());
        postService.refreshStatus(p);
        notifications.notify(p.getAuthor().getId(), "CLAIM_WITHDRAWN",
                "Una solicitud sobre “" + p.getTitle() + "” fue retirada", "/publicaciones/" + p.getId());
        return detail(c);
    }

    @Transactional(readOnly = true)
    public List<MessageView> messages(Long id) {
        Claim c = find(id);
        party(c);
        Long uid = currentUser.id();
        return messages.findTop200ByClaimIdOrderByCreatedAtAsc(id).stream().map(m -> new MessageView(m.getId(),
                m.getSender().publicName(), m.getSender().getId().equals(uid), roleOf(c, m.getSender()), m.getBody(),
                m.getCreatedAt())).toList();
    }

    @Transactional
    public MessageView sendMessage(Long id, MessageRequest req) {
        Claim c = find(id);
        Party party = party(c);
        if (!ClaimStatus.ACTIVE.contains(c.getStatus())) {
            throw ApiException.conflict("La conversación está cerrada porque la solicitud ya no está activa");
        }
        User sender = users.getReferenceById(currentUser.id());
        ClaimMessage m = new ClaimMessage();
        m.setClaim(c);
        m.setSender(sender);
        m.setBody(req.body().trim());
        messages.save(m);
        String link = "/solicitudes/" + c.getId();
        String text = "Nuevo mensaje sobre “" + c.getPost().getTitle() + "”";
        if (party != Party.CLAIMANT) notifications.notify(c.getClaimant().getId(), "CLAIM_MESSAGE", text, link);
        if (party != Party.AUTHOR) notifications.notify(c.getPost().getAuthor().getId(), "CLAIM_MESSAGE", text, link);
        User s = users.findById(currentUser.id()).orElseThrow();
        return new MessageView(m.getId(), s.publicName(), true, roleOf(c, s), m.getBody(), m.getCreatedAt());
    }

    // ---------- auxiliares ----------

    private Claim find(Long id) {
        return claims.findDetail(id).orElseThrow(() -> ApiException.notFound("Solicitud no encontrada"));
    }

    private Post lockPost(Claim c) {
        return posts.lockById(c.getPost().getId()).orElseThrow();
    }

    /** Determina el papel del usuario actual; quien no participa recibe 404 para no revelar que existe. */
    private Party party(Claim c) {
        Long uid = currentUser.id();
        if (c.getClaimant().getId().equals(uid)) return Party.CLAIMANT;
        if (c.getPost().getAuthor().getId().equals(uid)) return Party.AUTHOR;
        if (currentUser.canModerate()) return Party.MODERATOR;
        throw ApiException.notFound("Solicitud no encontrada");
    }

    private Party requireDecider(Claim c) {
        Party p = party(c);
        if (p == Party.CLAIMANT) {
            throw ApiException.forbidden("Solo el autor del anuncio o la moderación pueden resolver la solicitud");
        }
        return p;
    }

    private static void requireStatus(Claim c, ClaimStatus expected) {
        if (c.getStatus() != expected) {
            throw ApiException.conflict("La solicitud no está en un estado que permita esta acción");
        }
    }

    private void decide(Claim c, ClaimStatus status, String note) {
        c.setStatus(status);
        c.setDecidedAt(Instant.now());
        c.setDecidedBy(users.getReferenceById(currentUser.id()));
        c.setDecisionNote(note == null || note.isBlank() ? c.getDecisionNote() : note.trim());
    }

    private void logIfModerator(Party party, String action, Claim c, String note) {
        if (party == Party.MODERATOR) {
            moderationLog.record(action, "CLAIM", c.getId(), note);
        }
    }

    private static String roleOf(Claim c, User u) {
        if (u.getId().equals(c.getClaimant().getId())) return "CLAIMANT";
        if (u.getId().equals(c.getPost().getAuthor().getId())) return "AUTHOR";
        return "MODERATOR";
    }

    private ClaimSummary summary(Claim c, Post p) {
        return new ClaimSummary(c.getId(), p.getId(), p.getTitle(), p.getType(), p.getStatus(),
                c.getClaimant().publicName(), c.getStatus(), c.getCreatedAt());
    }

    private ClaimDetail detail(Claim c) {
        Party party = party(c);
        Post p = c.getPost();
        boolean privileged = party != Party.CLAIMANT;
        List<AnswerView> answers = c.getAnswers().stream()
                .map(a -> new AnswerView(a.getQuestion().getQuestion(), a.getAnswer())).toList();
        return new ClaimDetail(c.getId(), p.getId(), p.getTitle(), p.getType(), p.getStatus(),
                privileged ? p.getPrivateDetails() : null, c.getClaimant().publicName(), p.getAuthor().publicName(),
                c.getStatus(), c.getStatement(), answers, c.getDecisionNote(), c.getDecidedAt(), c.getCreatedAt(),
                party.name(), privileged, party == Party.CLAIMANT && ClaimStatus.ACTIVE.contains(c.getStatus()),
                ClaimStatus.ACTIVE.contains(c.getStatus()));
    }
}
