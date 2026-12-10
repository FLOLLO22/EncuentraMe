package utez.edu.mx.encuentrame.modules.auth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import utez.edu.mx.encuentrame.modules.users.*;

import java.time.Instant;

/**
 * Crea el primer administrador a partir de variables de entorno, solo si aún no existe ningún ADMIN.
 * Así no hay credenciales fijas en el código ni en las migraciones.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.admin-email}")
    private String email;
    @Value("${app.bootstrap.admin-password}")
    private String password;
    @Value("${app.bootstrap.admin-name}")
    private String name;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        if (email == null || email.isBlank() || password == null || !password.matches(AuthDtos.PASSWORD_REGEX)) {
            log.warn("No hay administrador. Define ENV_ADMIN_EMAIL y ENV_ADMIN_PASSWORD (8+ caracteres con letras y números) para crearlo.");
            return;
        }
        if (users.existsByEmailIgnoreCase(email.trim())) {
            log.warn("ENV_ADMIN_EMAIL ya pertenece a una cuenta existente; no se creó el administrador.");
            return;
        }
        User u = new User();
        u.setName(name);
        u.setEmail(email.trim().toLowerCase());
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setRole(Role.ADMIN);
        u.setStatus(UserStatus.ACTIVE);
        u.setEmailVerifiedAt(Instant.now());
        users.save(u);
        log.info("Administrador inicial creado.");
    }
}
