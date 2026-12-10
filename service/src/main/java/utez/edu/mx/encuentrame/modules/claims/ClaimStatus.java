package utez.edu.mx.encuentrame.modules.claims;

import java.util.EnumSet;
import java.util.Set;

/**
 * PENDING  → ACCEPTED | REJECTED (autor del anuncio o moderador) · WITHDRAWN (solicitante)
 * ACCEPTED → COMPLETED (autor o moderador confirman la entrega) · CANCELLED (autor o moderador: no se concretó)
 *          · WITHDRAWN (solicitante)
 */
public enum ClaimStatus {
    PENDING, ACCEPTED, REJECTED, WITHDRAWN, CANCELLED, COMPLETED;

    public static final Set<ClaimStatus> ACTIVE = EnumSet.of(PENDING, ACCEPTED);
}
