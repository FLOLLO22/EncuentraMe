package utez.edu.mx.encuentrame.modules.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utez.edu.mx.encuentrame.kernel.ApiException;
import utez.edu.mx.encuentrame.modules.auth.AuthDtos.*;
import utez.edu.mx.encuentrame.modules.community.Community;
import utez.edu.mx.encuentrame.modules.community.CommunityRepository;
import utez.edu.mx.encuentrame.modules.users.User;
import utez.edu.mx.encuentrame.modules.users.UserRepository;
import utez.edu.mx.encuentrame.modules.users.UserStatus;
import utez.edu.mx.encuentrame.security.*;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class AuthService {
    private static final Duration REUSE_LEEWAY = Duration.ofSeconds(20);
    private final UserRepository users;
    private final CommunityRepository communities;
    private final RefreshTokenRepository refreshTokens;
    private final EmailTokenRepository emailTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RateLimiter rateLimiter;
    private final MailService mail;

    @Value("${app.refresh.days}")
    private long refreshDays;
    @Value("${app.public-url}")
    private String publicUrl;
    @Value("${app.ratelimit.login-per-15min}")
    private int loginLimit;
    @Value("${app.ratelimit.register-per-hour}")
    private int registerLimit;

    public record Issued(SessionResponse session, String refreshToken) {
    }

    /** El registro deja la cuenta PENDING y envía un enlace de verificación; no inicia sesión. */
    @Transactional
    public void register(RegisterRequest req, String ip) {
        if (!rateLimiter.tryAcquire("register:" + ip, registerLimit, Duration.ofHours(1))) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Demasiados registros desde esta red. Intenta más tarde.");
        }
        String email = req.email().trim().toLowerCase();
        Community community = communities.current();
        if (!community.acceptsEmail(email)) {
            throw ApiException.badRequest("Usa tu correo institucional (" + String.join(", ", community.domains()) + ")");
        }
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Ya existe una cuenta con ese correo. Inicia sesión o recupera tu contraseña.");
        }
        User u = new User();
        u.setName(req.name().trim());
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(req.password()));
        users.save(u);
        sendVerification(u);
    }

    @Transactional
    public void resendVerification(String email, String ip) {
        if (!rateLimiter.tryAcquire("resend:" + ip, 5, Duration.ofHours(1))) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Demasiadas solicitudes. Intenta más tarde.");
        }
        // Respuesta idéntica exista o no la cuenta, para no revelar qué correos están registrados.
        users.findByEmailIgnoreCase(email.trim()).filter(u -> u.getStatus() == UserStatus.PENDING).ifPresent(this::sendVerification);
    }

    @Transactional
    public void verify(String rawToken) {
        EmailToken t = validToken(rawToken, EmailToken.Type.VERIFY);
        User u = t.getUser();
        t.setUsedAt(Instant.now());
        if (u.getStatus() == UserStatus.PENDING) {
            u.setStatus(UserStatus.ACTIVE);
            u.setEmailVerifiedAt(Instant.now());
        }
    }

    @Transactional
    public void forgotPassword(String email, String ip) {
        if (!rateLimiter.tryAcquire("forgot:" + ip, 5, Duration.ofHours(1))) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Demasiadas solicitudes. Intenta más tarde.");
        }
        users.findByEmailIgnoreCase(email.trim()).filter(u -> u.getStatus() == UserStatus.ACTIVE).ifPresent(u -> {
            String raw = createToken(u, EmailToken.Type.RESET, Duration.ofHours(1));
            mail.send(u.getEmail(), "Restablece tu contraseña de EncuentraMe",
                    "Hola " + u.getName() + ",\n\nPara crear una nueva contraseña abre este enlace (válido 1 hora):\n"
                            + publicUrl + "/restablecer?token=" + raw
                            + "\n\nSi no lo solicitaste, ignora este mensaje; tu contraseña no cambiará.");
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        EmailToken t = validToken(req.token(), EmailToken.Type.RESET);
        t.setUsedAt(Instant.now());
        User u = t.getUser();
        u.setPasswordHash(passwordEncoder.encode(req.password()));
        refreshTokens.deleteAllForUser(u.getId());
    }

    @Transactional
    public Issued login(LoginRequest req, String ip) {
        String email = req.email().trim().toLowerCase();
        String key = "login:" + ip + ":" + email;
        if (!rateLimiter.tryAcquire(key, loginLimit, Duration.ofMinutes(15))) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Demasiados intentos. Espera unos minutos.");
        }
        User u = users.findByEmailIgnoreCase(email)
                .filter(x -> passwordEncoder.matches(req.password(), x.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Correo o contraseña incorrectos"));
        if (u.getStatus() == UserStatus.PENDING) {
            throw ApiException.forbidden("Verifica tu correo antes de iniciar sesión. Revisa tu bandeja de entrada.");
        }
        if (u.getStatus() == UserStatus.SUSPENDED) {
            throw ApiException.forbidden("Tu cuenta está suspendida. Contacta a la administración de la comunidad.");
        }
        rateLimiter.reset(key);
        return issue(u);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Issued refresh(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.unauthorized("Sesión expirada");
        }
        RefreshToken stored = refreshTokens.findByHash(Tokens.sha256(raw))
                .orElseThrow(() -> ApiException.unauthorized("Sesión expirada"));
        Instant now = Instant.now();
        if (stored.getRevokedAt() != null) {
            // Margen de reutilización: una petición de renovación cancelada (recarga, cambio de red) puede dejar
            // al navegador con el token recién rotado. Dentro de este margen se trata como reintento legítimo;
            // fuera de él se considera robo y se cierran todas las sesiones.
            if (stored.getRevokedAt().isAfter(now.minus(REUSE_LEEWAY)) && stored.getExpiresAt().isAfter(now)
                    && stored.getUser().getStatus() == UserStatus.ACTIVE) {
                return issue(stored.getUser());
            }
            refreshTokens.deleteAllForUser(stored.getUser().getId());
            throw ApiException.unauthorized("Sesión expirada");
        }
        stored.setRevokedAt(now);
        if (stored.getExpiresAt().isBefore(now) || stored.getUser().getStatus() != UserStatus.ACTIVE) {
            throw ApiException.unauthorized("Sesión expirada");
        }
        return issue(stored.getUser());
    }

    @Transactional
    public void logout(String raw) {
        if (raw != null && !raw.isBlank()) {
            refreshTokens.deleteByHash(Tokens.sha256(raw));
        }
    }

    @Transactional
    public void revokeAll(Long userId) {
        refreshTokens.deleteAllForUser(userId);
    }

    @Scheduled(cron = "0 20 3 * * *")
    @Transactional
    public void purgeExpired() {
        refreshTokens.deleteExpired(Instant.now().minus(1, ChronoUnit.DAYS));
    }

    private void sendVerification(User u) {
        String raw = createToken(u, EmailToken.Type.VERIFY, Duration.ofHours(24));
        mail.send(u.getEmail(), "Verifica tu cuenta de EncuentraMe",
                "Hola " + u.getName() + ",\n\nConfirma tu correo abriendo este enlace (válido 24 horas):\n"
                        + publicUrl + "/verificar?token=" + raw
                        + "\n\nSi no creaste esta cuenta, ignora este mensaje.");
    }

    private String createToken(User u, EmailToken.Type type, Duration ttl) {
        emailTokens.invalidateAll(u.getId(), type, Instant.now());
        String raw = Tokens.random();
        EmailToken t = new EmailToken();
        t.setUser(u);
        t.setType(type);
        t.setTokenHash(Tokens.sha256(raw));
        t.setExpiresAt(Instant.now().plus(ttl));
        emailTokens.save(t);
        return raw;
    }

    private EmailToken validToken(String raw, EmailToken.Type type) {
        EmailToken t = emailTokens.findByHash(Tokens.sha256(raw.trim()), type)
                .orElseThrow(() -> ApiException.badRequest("El enlace no es válido"));
        if (t.getUsedAt() != null || t.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.badRequest("El enlace ya fue usado o expiró. Solicita uno nuevo.");
        }
        return t;
    }

    private Issued issue(User u) {
        String raw = Tokens.random();
        RefreshToken token = new RefreshToken();
        token.setUser(u);
        token.setTokenHash(Tokens.sha256(raw));
        token.setExpiresAt(Instant.now().plus(refreshDays, ChronoUnit.DAYS));
        refreshTokens.save(token);
        return new Issued(new SessionResponse(jwtService.createAccessToken(u), jwtService.accessSeconds(),
                new SessionUser(u.getId(), u.getName(), u.getEmail(), u.getRole().name())), raw);
    }
}
