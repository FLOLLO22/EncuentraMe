package utez.edu.mx.encuentrame.modules.moderation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utez.edu.mx.encuentrame.kernel.*;
import utez.edu.mx.encuentrame.modules.community.CommunityRepository;
import utez.edu.mx.encuentrame.modules.notifications.NotificationService;
import utez.edu.mx.encuentrame.modules.posts.*;
import utez.edu.mx.encuentrame.modules.users.UserRepository;
import utez.edu.mx.encuentrame.security.CurrentUser;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ModerationService {
    private final ReportRepository reports;
    private final PostRepository posts;
    private final PostService postService;
    private final UserRepository users;
    private final CommunityRepository communities;
    private final CurrentUser currentUser;
    private final ModerationLog log;
    private final ModerationActionRepository actions;
    private final NotificationService notifications;

    @Value("${app.limits.reports-per-day}")
    private int reportsPerDay;

    public record ReportRequest(@NotNull(message = "Selecciona un motivo") Report.Reason reason,
                                @Size(max = 500, message = "Máximo 500 caracteres") String details) {
    }

    public record ReasonRequest(@Size(max = 500, message = "Máximo 500 caracteres") String reason) {
    }

    public record ReportView(Long id, Long postId, String postTitle, PostStatus postStatus, boolean postHidden,
                             String postAuthor, String reporterName, Report.Reason reason, String details,
                             Report.Status status, Instant createdAt) {
    }

    public record ActionView(Long id, String actorName, String action, String targetType, Long targetId, String reason,
                             Instant createdAt) {
    }

    /** Un usuario reporta una publicación; al llegar al umbral de la comunidad, se oculta automáticamente. */
    @Transactional
    public void report(Long postId, ReportRequest req) {
        Long uid = currentUser.id();
        Post p = posts.lockById(postId).orElseThrow(() -> ApiException.notFound("Publicación no encontrada"));
        postService.assertCanView(p);
        if (p.getAuthor().getId().equals(uid)) {
            throw ApiException.badRequest("No puedes reportar tu propia publicación");
        }
        if (reports.existsByPostIdAndReporterId(postId, uid)) {
            throw ApiException.conflict("Ya reportaste esta publicación; la moderación la revisará");
        }
        if (reports.countByReporterIdAndCreatedAtAfter(uid, Instant.now().minus(1, ChronoUnit.DAYS)) >= reportsPerDay) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Alcanzaste el límite de reportes por día");
        }
        Report r = new Report();
        r.setPost(p);
        r.setReporter(users.getReferenceById(uid));
        r.setReason(req.reason());
        r.setDetails(req.details() == null || req.details().isBlank() ? null : req.details().trim());
        reports.save(r);

        int threshold = communities.current().getAutoHideThreshold();
        if (!p.isHidden() && p.getStatus() != PostStatus.REMOVED
                && reports.countByPostIdAndStatus(postId, Report.Status.OPEN) >= threshold) {
            p.setHidden(true);
            log.recordSystem("POST_AUTO_HIDDEN", "POST", p.getId(), "Alcanzó " + threshold + " reportes");
            notifications.notify(p.getAuthor().getId(), "POST_HIDDEN",
                    "Tu publicación “" + p.getTitle() + "” se ocultó temporalmente mientras moderación la revisa", "/publicaciones/" + p.getId());
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<ReportView> reports(Report.Status status, Integer page, Integer size) {
        return PageResponse.of(reports.findByStatus(status == null ? Report.Status.OPEN : status,
                Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))), r -> new ReportView(r.getId(),
                r.getPost().getId(), r.getPost().getTitle(), r.getPost().getStatus(), r.getPost().isHidden(),
                r.getPost().getAuthor().publicName(), r.getReporter().publicName(), r.getReason(), r.getDetails(),
                r.getStatus(), r.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public PageResponse<PostDtos.PostSummary> hiddenPosts(Integer page, Integer size) {
        return PageResponse.of(posts.findByHiddenTrueAndStatusIn(PostStatus.PUBLIC,
                Pages.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt"))), p -> new PostDtos.PostSummary(p.getId(),
                p.getType(), p.getTitle(), p.getDescription().length() > 160 ? p.getDescription().substring(0, 157) + "…" : p.getDescription(),
                new PostDtos.Option(p.getCategory().getId(), p.getCategory().getName()),
                new PostDtos.Option(p.getZone().getId(), p.getZone().getName()), p.getIncidentDate(), p.getStatus(),
                p.getAuthor().publicName(), null, p.getCreatedAt()));
    }

    @Transactional
    public void hide(Long postId, String reason) {
        Post p = lock(postId);
        if (p.isHidden()) throw ApiException.conflict("La publicación ya está oculta");
        p.setHidden(true);
        log.record("POST_HIDDEN", "POST", postId, reason);
        notifications.notify(p.getAuthor().getId(), "POST_HIDDEN",
                "Moderación ocultó temporalmente “" + p.getTitle() + "”", "/publicaciones/" + p.getId());
    }

    /** Restablece la visibilidad y descarta los reportes abiertos. */
    @Transactional
    public void restore(Long postId, String reason) {
        Post p = lock(postId);
        if (p.getStatus() == PostStatus.REMOVED) throw ApiException.conflict("Una publicación retirada no se puede restaurar");
        p.setHidden(false);
        closeReports(postId, Report.Status.DISMISSED);
        log.record("POST_RESTORED", "POST", postId, reason);
        notifications.notify(p.getAuthor().getId(), "POST_RESTORED",
                "Tu publicación “" + p.getTitle() + "” vuelve a estar visible", "/publicaciones/" + p.getId());
    }

    /** Retira definitivamente una publicación inapropiada; cancela solicitudes activas. */
    @Transactional
    public void remove(Long postId, String reason) {
        Post p = lock(postId);
        if (p.getStatus() == PostStatus.REMOVED) throw ApiException.conflict("La publicación ya fue retirada");
        postService.cancelActiveClaims(p, "La publicación fue retirada por moderación");
        p.setStatus(PostStatus.REMOVED);
        p.setHidden(true);
        closeReports(postId, Report.Status.ACTIONED);
        log.record("POST_REMOVED", "POST", postId, reason);
        notifications.notify(p.getAuthor().getId(), "POST_REMOVED",
                "Moderación retiró tu publicación “" + p.getTitle() + "”" + (reason == null || reason.isBlank() ? "" : ": " + reason.trim()),
                "/publicaciones/" + p.getId());
    }

    @Transactional
    public void dismiss(Long reportId) {
        Report r = reports.findById(reportId).orElseThrow(() -> ApiException.notFound("Reporte no encontrado"));
        if (r.getStatus() != Report.Status.OPEN) throw ApiException.conflict("El reporte ya fue atendido");
        r.setStatus(Report.Status.DISMISSED);
        r.setResolvedAt(Instant.now());
        r.setResolvedBy(users.getReferenceById(currentUser.id()));
        log.record("REPORT_DISMISSED", "REPORT", reportId, null);
    }

    @Transactional(readOnly = true)
    public PageResponse<ActionView> actions(Integer page, Integer size) {
        return PageResponse.of(actions.findAllBy(Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"))),
                a -> new ActionView(a.getId(), a.getActor() == null ? "Sistema" : a.getActor().getName(), a.getAction(),
                        a.getTargetType(), a.getTargetId(), a.getReason(), a.getCreatedAt()));
    }

    private Post lock(Long id) {
        return posts.lockById(id).orElseThrow(() -> ApiException.notFound("Publicación no encontrada"));
    }

    private void closeReports(Long postId, Report.Status status) {
        List<Report> open = reports.findByPostIdAndStatus(postId, Report.Status.OPEN);
        for (Report r : open) {
            r.setStatus(status);
            r.setResolvedAt(Instant.now());
            r.setResolvedBy(users.getReferenceById(currentUser.id()));
        }
    }
}
