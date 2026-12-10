package utez.edu.mx.encuentrame.modules.posts;

import java.util.EnumSet;
import java.util.Set;

/**
 * PUBLISHED  → IN_REVIEW  (automático al existir una solicitud pendiente o aceptada)
 * IN_REVIEW  → PUBLISHED  (automático si todas las solicitudes se rechazan, retiran o cancelan)
 * IN_REVIEW  → RESOLVED   (autor o moderador confirma la devolución de la solicitud aceptada)
 * PUBLISHED/IN_REVIEW → CLOSED  (autor o moderador)
 * PUBLISHED/IN_REVIEW → REMOVED (solo moderador, por contenido inapropiado)
 * RESOLVED, CLOSED y REMOVED son estados finales.
 */
public enum PostStatus {
    PUBLISHED, IN_REVIEW, RESOLVED, CLOSED, REMOVED;

    public static final Set<PostStatus> OPEN = EnumSet.of(PUBLISHED, IN_REVIEW);
    public static final Set<PostStatus> PUBLIC = EnumSet.of(PUBLISHED, IN_REVIEW, RESOLVED);

    public boolean isOpen() {
        return OPEN.contains(this);
    }
}
