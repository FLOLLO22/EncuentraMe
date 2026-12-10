package utez.edu.mx.encuentrame.modules.users;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.encuentrame.kernel.*;
import utez.edu.mx.encuentrame.modules.auth.AuthDtos;
import utez.edu.mx.encuentrame.modules.auth.AuthService;
import utez.edu.mx.encuentrame.modules.moderation.ModerationLog;
import utez.edu.mx.encuentrame.security.CurrentUser;

import java.time.Instant;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UserController {
    private final UserRepository users;
    private final CurrentUser currentUser;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final ModerationLog log;

    public record ProfileView(Long id, String name, String publicName, String email, Role role) {
        static ProfileView of(User u) {
            return new ProfileView(u.getId(), u.getName(), u.publicName(), u.getEmail(), u.getRole());
        }
    }

    public record AdminUserView(Long id, String name, String email, Role role, UserStatus status, Instant createdAt) {
        static AdminUserView of(User u) {
            return new AdminUserView(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.getStatus(), u.getCreatedAt());
        }
    }

    public record ProfileRequest(@NotBlank(message = "El nombre es obligatorio") @Size(max = 120, message = "Máximo 120 caracteres") String name) {
    }

    public record PasswordRequest(@NotBlank(message = "Escribe tu contraseña actual") String currentPassword,
                                  @NotBlank @Pattern(regexp = AuthDtos.PASSWORD_REGEX, message = AuthDtos.PASSWORD_MESSAGE) String newPassword) {
    }

    public record RoleRequest(@NotNull(message = "Selecciona un rol") Role role) {
    }

    public record StatusRequest(@NotNull(message = "Selecciona un estado") UserStatus status,
                                @Size(max = 500, message = "Máximo 500 caracteres") String reason) {
    }

    @GetMapping("/profile")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<ProfileView>> profile() {
        return ApiResponse.ok(ProfileView.of(me()));
    }

    @PutMapping("/profile")
    @Transactional
    public ResponseEntity<ApiResponse<ProfileView>> updateProfile(@Valid @RequestBody ProfileRequest req) {
        User u = me();
        u.setName(req.name().trim());
        return ApiResponse.ok(ProfileView.of(u));
    }

    @PutMapping("/profile/password")
    @Transactional
    public ResponseEntity<ApiResponse<Object>> changePassword(@Valid @RequestBody PasswordRequest req) {
        User u = me();
        if (!passwordEncoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw ApiException.badRequest("La contraseña actual no es correcta");
        }
        u.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        authService.revokeAll(u.getId());
        return ApiResponse.ok(null);
    }

    @GetMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PageResponse<AdminUserView>>> list(@RequestParam(required = false) String q,
                                                                        @RequestParam(required = false) Role role,
                                                                        @RequestParam(required = false) UserStatus status,
                                                                        @RequestParam(required = false) Integer page,
                                                                        @RequestParam(required = false) Integer size) {
        String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase() + "%";
        return ApiResponse.ok(PageResponse.of(users.search(like, role, status, Pages.of(page, size, Sort.by("name"))), AdminUserView::of));
    }

    @PutMapping("/admin/users/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<ApiResponse<AdminUserView>> changeRole(@PathVariable Long id, @Valid @RequestBody RoleRequest req) {
        User u = other(id);
        if (u.getRole() == Role.ADMIN && req.role() != Role.ADMIN
                && users.countByRoleAndStatus(Role.ADMIN, UserStatus.ACTIVE) <= 1) {
            throw ApiException.badRequest("Debe quedar al menos un administrador activo");
        }
        u.setRole(req.role());
        authService.revokeAll(u.getId()); // obliga a renovar sesión con el nuevo rol
        log.record("USER_ROLE_CHANGED", "USER", id, req.role().name());
        return ApiResponse.ok(AdminUserView.of(u));
    }

    @PutMapping("/admin/users/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<ApiResponse<AdminUserView>> changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        User u = other(id);
        if (req.status() == UserStatus.PENDING) {
            throw ApiException.badRequest("Estado no permitido");
        }
        if (u.getStatus() == UserStatus.PENDING && req.status() == UserStatus.ACTIVE) {
            u.setEmailVerifiedAt(Instant.now()); // activación manual por administración
        }
        u.setStatus(req.status());
        if (req.status() == UserStatus.SUSPENDED) {
            authService.revokeAll(u.getId());
        }
        log.record(req.status() == UserStatus.SUSPENDED ? "USER_SUSPENDED" : "USER_ACTIVATED", "USER", id, req.reason());
        return ApiResponse.ok(AdminUserView.of(u));
    }

    private User me() {
        return users.findById(currentUser.id()).orElseThrow(() -> ApiException.unauthorized("Sesión no válida"));
    }

    private User other(Long id) {
        if (id.equals(currentUser.id())) {
            throw ApiException.badRequest("No puedes modificar tu propia cuenta desde aquí");
        }
        return users.findById(id).orElseThrow(() -> ApiException.notFound("Usuario no encontrado"));
    }
}
