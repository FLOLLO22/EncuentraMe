package utez.edu.mx.encuentrame.modules.notifications;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Notificaciones dentro de la aplicación. Los mensajes nunca incluyen datos de contacto ni detalles privados. */
@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository repository;

    public void notify(Long userId, String type, String message, String link) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setMessage(message.length() > 255 ? message.substring(0, 252) + "…" : message);
        n.setLink(link);
        repository.save(n);
    }
}
