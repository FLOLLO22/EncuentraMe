package utez.edu.mx.encuentrame.modules.auth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Envía correos transaccionales. En modo "log" (solo desarrollo) escribe el enlace en la consola
 * en lugar de enviarlo; nunca debe usarse ese modo en producción.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MailService {
    private final JavaMailSender sender;

    @Value("${app.mail.mode}")
    private String mode;

    @Value("${app.mail.from}")
    private String from;

    public void send(String to, String subject, String body) {
        if ("log".equalsIgnoreCase(mode)) {
            log.warn("[MODO DESARROLLO] Correo no enviado. Para: {} | Asunto: {}\n{}", to, subject, body);
            return;
        }
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(from);
        msg.setTo(to);
        msg.setSubject(subject);
        msg.setText(body);
        try {
            sender.send(msg);
        } catch (MailException e) {
            log.error("No se pudo enviar el correo ({}): {}", subject, e.getClass().getSimpleName());
            throw new utez.edu.mx.encuentrame.kernel.ApiException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo enviar el correo. Intenta más tarde.");
        }
    }
}
