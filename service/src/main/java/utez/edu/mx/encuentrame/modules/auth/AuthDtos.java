package utez.edu.mx.encuentrame.modules.auth;

import jakarta.validation.constraints.*;

public final class AuthDtos {
    private AuthDtos() {
    }

    public static final String PASSWORD_REGEX = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$";
    public static final String PASSWORD_MESSAGE = "La contraseña debe tener entre 8 y 72 caracteres e incluir letras y números";

    public record LoginRequest(@NotBlank(message = "El correo es obligatorio") @Email(message = "Correo inválido") String email,
                               @NotBlank(message = "La contraseña es obligatoria") String password) {
    }

    public record RegisterRequest(
            @NotBlank(message = "Tu nombre es obligatorio") @Size(max = 120, message = "Máximo 120 caracteres") String name,
            @NotBlank(message = "El correo es obligatorio") @Email(message = "Correo inválido") @Size(max = 160) String email,
            @NotBlank(message = "La contraseña es obligatoria") @Pattern(regexp = PASSWORD_REGEX, message = PASSWORD_MESSAGE) String password) {
    }

    public record TokenRequest(@NotBlank(message = "Falta el código") @Size(max = 100) String token) {
    }

    public record EmailRequest(@NotBlank(message = "El correo es obligatorio") @Email(message = "Correo inválido") String email) {
    }

    public record ResetPasswordRequest(@NotBlank(message = "Falta el código") @Size(max = 100) String token,
                                       @NotBlank(message = "La contraseña es obligatoria") @Pattern(regexp = PASSWORD_REGEX, message = PASSWORD_MESSAGE) String password) {
    }

    public record SessionUser(Long id, String name, String email, String role) {
    }

    public record SessionResponse(String accessToken, long expiresIn, SessionUser user) {
    }
}
