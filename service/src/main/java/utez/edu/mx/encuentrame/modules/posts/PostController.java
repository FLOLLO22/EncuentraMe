package utez.edu.mx.encuentrame.modules.posts;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import utez.edu.mx.encuentrame.kernel.ApiResponse;
import utez.edu.mx.encuentrame.kernel.PageResponse;
import utez.edu.mx.encuentrame.modules.posts.PostDtos.*;
import utez.edu.mx.encuentrame.storage.StorageService;

import java.time.LocalDate;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PostController {
    private final PostService service;
    private final StorageService storage;

    @GetMapping("/posts")
    public ResponseEntity<ApiResponse<PageResponse<PostSummary>>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) PostType type,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long zoneId,
            @RequestParam(required = false) PostStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(service.search(q, type, categoryId, zoneId, status, from, to, page, size));
    }

    @GetMapping("/posts/mine")
    public ResponseEntity<ApiResponse<PageResponse<PostSummary>>> mine(@RequestParam(required = false) Integer page,
                                                                      @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(service.mine(page, size));
    }

    @GetMapping("/posts/{id}")
    public ResponseEntity<ApiResponse<PostDetail>> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @PostMapping("/posts")
    public ResponseEntity<ApiResponse<PostDetail>> create(@Valid @RequestBody PostRequest req) {
        return ApiResponse.created(service.create(req));
    }

    @PutMapping("/posts/{id}")
    public ResponseEntity<ApiResponse<PostDetail>> update(@PathVariable Long id, @Valid @RequestBody PostRequest req) {
        return ApiResponse.ok(service.update(id, req));
    }

    @PostMapping("/posts/{id}/close")
    public ResponseEntity<ApiResponse<PostDetail>> close(@PathVariable Long id, @Valid @RequestBody(required = false) CloseRequest req) {
        return ApiResponse.ok(service.close(id, req == null ? null : req.reason()));
    }

    @PostMapping(value = "/posts/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<PostDetail>> addImage(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return ApiResponse.created(service.addImage(id, file));
    }

    @DeleteMapping("/posts/{id}/images/{imageId}")
    public ResponseEntity<ApiResponse<PostDetail>> removeImage(@PathVariable Long id, @PathVariable Long imageId) {
        return ApiResponse.ok(service.removeImage(id, imageId));
    }

    /** Las imágenes se sirven solo con sesión y según la visibilidad del anuncio; nunca en caché pública. */
    @GetMapping("/images/{imageId}")
    public ResponseEntity<byte[]> image(@PathVariable Long imageId) {
        PostImage img = service.image(imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .body(storage.load(img.getStorageKey()));
    }
}
