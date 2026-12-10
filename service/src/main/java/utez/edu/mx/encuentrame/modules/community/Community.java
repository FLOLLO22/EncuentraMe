package utez.edu.mx.encuentrame.modules.community;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import utez.edu.mx.encuentrame.kernel.BaseEntity;

import java.util.Arrays;
import java.util.List;

/** Configuración de la única comunidad del despliegue (fila id=1). */
@Entity
@Table(name = "community")
@Getter
@Setter
@NoArgsConstructor
public class Community extends BaseEntity {
    public static final long ID = 1L;

    @Id
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String description;

    /** Dominios de correo permitidos separados por coma (ej. "utez.edu.mx"). Vacío = cualquier dominio. */
    @Column(name = "allowed_domains", length = 500)
    private String allowedDomains;

    /** Número de reportes abiertos de usuarios distintos que ocultan automáticamente una publicación. */
    @Column(name = "auto_hide_threshold", nullable = false)
    private int autoHideThreshold;

    public List<String> domains() {
        if (allowedDomains == null || allowedDomains.isBlank()) {
            return List.of();
        }
        return Arrays.stream(allowedDomains.split(",")).map(String::trim).map(String::toLowerCase)
                .filter(s -> !s.isEmpty()).toList();
    }

    public boolean acceptsEmail(String email) {
        List<String> d = domains();
        if (d.isEmpty()) {
            return true;
        }
        String domain = email.substring(email.lastIndexOf('@') + 1).toLowerCase();
        return d.contains(domain);
    }
}
