package utez.edu.mx.encuentrame.modules.notifications;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.encuentrame.kernel.*;
import utez.edu.mx.encuentrame.security.CurrentUser;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationRepository repository;
    private final CurrentUser currentUser;

    public record NotificationResponse(Long id, String type, String message, String link, boolean read, Instant createdAt) {
        static NotificationResponse of(Notification n) {
            return new NotificationResponse(n.getId(), n.getType(), n.getMessage(), n.getLink(), n.getReadAt() != null, n.getCreatedAt());
        }
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> list(@RequestParam(required = false) Integer page,
                                                                               @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(PageResponse.of(repository.findByUserId(currentUser.id(),
                Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"))), NotificationResponse::of));
    }

    @GetMapping("/unread-count")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Map<String, Long>>> unread() {
        return ApiResponse.ok(Map.of("count", repository.countByUserIdAndReadAtIsNull(currentUser.id())));
    }

    @PostMapping("/{id}/read")
    @Transactional
    public ResponseEntity<ApiResponse<Object>> read(@PathVariable Long id) {
        Notification n = repository.findByIdAndUserId(id, currentUser.id())
                .orElseThrow(() -> ApiException.notFound("Notificación no encontrada"));
        if (n.getReadAt() == null) {
            n.setReadAt(Instant.now());
        }
        return ApiResponse.ok(null);
    }

    @PostMapping("/read-all")
    @Transactional
    public ResponseEntity<ApiResponse<Object>> readAll() {
        repository.markAllRead(currentUser.id(), Instant.now());
        return ApiResponse.ok(null);
    }
}
