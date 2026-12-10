package utez.edu.mx.encuentrame.modules.claims;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.encuentrame.kernel.ApiResponse;
import utez.edu.mx.encuentrame.kernel.PageResponse;
import utez.edu.mx.encuentrame.modules.claims.ClaimDtos.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ClaimController {
    private final ClaimService service;

    @PostMapping("/posts/{postId}/claims")
    public ResponseEntity<ApiResponse<ClaimDetail>> create(@PathVariable Long postId, @Valid @RequestBody ClaimRequest req) {
        return ApiResponse.created(service.create(postId, req));
    }

    @GetMapping("/posts/{postId}/claims")
    public ResponseEntity<ApiResponse<List<ClaimSummary>>> forPost(@PathVariable Long postId) {
        return ApiResponse.ok(service.forPost(postId));
    }

    @GetMapping("/claims/mine")
    public ResponseEntity<ApiResponse<PageResponse<ClaimSummary>>> mine(@RequestParam(required = false) Integer page,
                                                                       @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(service.mine(page, size));
    }

    @GetMapping("/claims/{id}")
    public ResponseEntity<ApiResponse<ClaimDetail>> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @PostMapping("/claims/{id}/accept")
    public ResponseEntity<ApiResponse<ClaimDetail>> accept(@PathVariable Long id, @Valid @RequestBody(required = false) DecisionRequest req) {
        return ApiResponse.ok(service.accept(id, note(req)));
    }

    @PostMapping("/claims/{id}/reject")
    public ResponseEntity<ApiResponse<ClaimDetail>> reject(@PathVariable Long id, @Valid @RequestBody(required = false) DecisionRequest req) {
        return ApiResponse.ok(service.reject(id, note(req)));
    }

    @PostMapping("/claims/{id}/cancel")
    public ResponseEntity<ApiResponse<ClaimDetail>> cancel(@PathVariable Long id, @Valid @RequestBody(required = false) DecisionRequest req) {
        return ApiResponse.ok(service.cancel(id, note(req)));
    }

    @PostMapping("/claims/{id}/complete")
    public ResponseEntity<ApiResponse<ClaimDetail>> complete(@PathVariable Long id, @Valid @RequestBody(required = false) DecisionRequest req) {
        return ApiResponse.ok(service.complete(id, note(req)));
    }

    @PostMapping("/claims/{id}/withdraw")
    public ResponseEntity<ApiResponse<ClaimDetail>> withdraw(@PathVariable Long id) {
        return ApiResponse.ok(service.withdraw(id));
    }

    @GetMapping("/claims/{id}/messages")
    public ResponseEntity<ApiResponse<List<MessageView>>> messages(@PathVariable Long id) {
        return ApiResponse.ok(service.messages(id));
    }

    @PostMapping("/claims/{id}/messages")
    public ResponseEntity<ApiResponse<MessageView>> send(@PathVariable Long id, @Valid @RequestBody MessageRequest req) {
        return ApiResponse.created(service.sendMessage(id, req));
    }

    private static String note(DecisionRequest req) {
        return req == null ? null : req.note();
    }
}
