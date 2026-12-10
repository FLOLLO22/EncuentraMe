package utez.edu.mx.encuentrame.modules.moderation;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.encuentrame.kernel.ApiResponse;
import utez.edu.mx.encuentrame.kernel.PageResponse;
import utez.edu.mx.encuentrame.modules.moderation.ModerationService.*;
import utez.edu.mx.encuentrame.modules.posts.PostDtos;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ModerationController {
    private final ModerationService service;

    @PostMapping("/posts/{id}/reports")
    public ResponseEntity<ApiResponse<Object>> report(@PathVariable Long id, @Valid @RequestBody ReportRequest req) {
        service.report(id, req);
        return ApiResponse.of(org.springframework.http.HttpStatus.CREATED, "Gracias. Moderación revisará la publicación.", null);
    }

    @GetMapping("/moderation/reports")
    @PreAuthorize("hasAnyRole('MODERATOR','ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<ReportView>>> reports(@RequestParam(required = false) Report.Status status,
                                                                        @RequestParam(required = false) Integer page,
                                                                        @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(service.reports(status, page, size));
    }

    @GetMapping("/moderation/hidden-posts")
    @PreAuthorize("hasAnyRole('MODERATOR','ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<PostDtos.PostSummary>>> hidden(@RequestParam(required = false) Integer page,
                                                                                 @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(service.hiddenPosts(page, size));
    }

    @PostMapping("/moderation/posts/{id}/hide")
    @PreAuthorize("hasAnyRole('MODERATOR','ADMIN')")
    public ResponseEntity<ApiResponse<Object>> hide(@PathVariable Long id, @Valid @RequestBody(required = false) ReasonRequest req) {
        service.hide(id, req == null ? null : req.reason());
        return ApiResponse.ok(null);
    }

    @PostMapping("/moderation/posts/{id}/restore")
    @PreAuthorize("hasAnyRole('MODERATOR','ADMIN')")
    public ResponseEntity<ApiResponse<Object>> restore(@PathVariable Long id, @Valid @RequestBody(required = false) ReasonRequest req) {
        service.restore(id, req == null ? null : req.reason());
        return ApiResponse.ok(null);
    }

    @PostMapping("/moderation/posts/{id}/remove")
    @PreAuthorize("hasAnyRole('MODERATOR','ADMIN')")
    public ResponseEntity<ApiResponse<Object>> remove(@PathVariable Long id, @Valid @RequestBody(required = false) ReasonRequest req) {
        service.remove(id, req == null ? null : req.reason());
        return ApiResponse.ok(null);
    }

    @PostMapping("/moderation/reports/{id}/dismiss")
    @PreAuthorize("hasAnyRole('MODERATOR','ADMIN')")
    public ResponseEntity<ApiResponse<Object>> dismiss(@PathVariable Long id) {
        service.dismiss(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/moderation/actions")
    @PreAuthorize("hasAnyRole('MODERATOR','ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<ActionView>>> actions(@RequestParam(required = false) Integer page,
                                                                        @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(service.actions(page, size));
    }
}
