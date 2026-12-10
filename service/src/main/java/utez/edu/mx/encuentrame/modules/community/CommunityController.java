package utez.edu.mx.encuentrame.modules.community;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.encuentrame.kernel.ApiResponse;
import utez.edu.mx.encuentrame.modules.moderation.ModerationLog;

import java.util.List;

@RestController
@RequestMapping("/api/community")
@RequiredArgsConstructor
public class CommunityController {
    private final CommunityRepository repository;
    private final ModerationLog moderationLog;

    public record PublicInfo(String name, String description, List<String> allowedDomains) {
    }

    public record Settings(String name, String description, List<String> allowedDomains, int autoHideThreshold) {
    }

    public record SettingsRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 120, message = "Máximo 120 caracteres") String name,
            @Size(max = 500, message = "Máximo 500 caracteres") String description,
            @Size(max = 10, message = "Máximo 10 dominios")
            List<@Pattern(regexp = "^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", message = "Dominio inválido") String> allowedDomains,
            @NotNull(message = "Indica el umbral") @Min(value = 1, message = "Mínimo 1") @Max(value = 50, message = "Máximo 50") Integer autoHideThreshold) {
    }

    /** Datos mínimos para la pantalla de registro (sin sesión). */
    @GetMapping("/public")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PublicInfo>> publicInfo() {
        Community c = repository.current();
        return ApiResponse.ok(new PublicInfo(c.getName(), c.getDescription(), c.domains()));
    }

    @GetMapping("/settings")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Settings>> settings() {
        Community c = repository.current();
        return ApiResponse.ok(new Settings(c.getName(), c.getDescription(), c.domains(), c.getAutoHideThreshold()));
    }

    @PutMapping("/settings")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<ApiResponse<Settings>> update(@Valid @RequestBody SettingsRequest req) {
        Community c = repository.current();
        c.setName(req.name().trim());
        c.setDescription(req.description() == null || req.description().isBlank() ? null : req.description().trim());
        List<String> domains = req.allowedDomains() == null ? List.of()
                : req.allowedDomains().stream().map(String::trim).map(String::toLowerCase).distinct().toList();
        c.setAllowedDomains(domains.isEmpty() ? null : String.join(",", domains));
        c.setAutoHideThreshold(req.autoHideThreshold());
        moderationLog.record("COMMUNITY_UPDATED", "COMMUNITY", c.getId(), null);
        return ApiResponse.ok(new Settings(c.getName(), c.getDescription(), c.domains(), c.getAutoHideThreshold()));
    }
}
