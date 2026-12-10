package utez.edu.mx.encuentrame.modules.posts;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class PostDtos {
    private PostDtos() {
    }

    public record PostRequest(
            @NotNull(message = "Indica si perdiste o encontraste el objeto") PostType type,
            @NotBlank(message = "El título es obligatorio") @Size(min = 5, max = 120, message = "Entre 5 y 120 caracteres") String title,
            @NotBlank(message = "La descripción es obligatoria") @Size(min = 10, max = 2000, message = "Entre 10 y 2000 caracteres") String description,
            @Size(max = 1000, message = "Máximo 1000 caracteres") String privateDetails,
            @NotNull(message = "Selecciona una categoría") Long categoryId,
            @NotNull(message = "Selecciona una zona") Long zoneId,
            @NotNull(message = "Indica la fecha aproximada") @PastOrPresent(message = "La fecha no puede ser futura") LocalDate incidentDate,
            @Size(max = 3, message = "Máximo 3 preguntas")
            List<@NotBlank(message = "La pregunta no puede estar vacía") @Size(max = 200, message = "Máximo 200 caracteres") String> questions) {
    }

    public record Option(Long id, String name) {
    }

    public record ImageRef(Long id, int width, int height) {
    }

    public record PostSummary(Long id, PostType type, String title, String excerpt, Option category, Option zone,
                              LocalDate incidentDate, PostStatus status, String authorName, Long coverImageId,
                              Instant createdAt) {
    }

    public record QuestionRef(Long id, String question) {
    }

    /**
     * privateDetails y claimCount solo se llenan para el autor o la moderación.
     * El autor se identifica con nombre público (sin correo ni teléfono).
     */
    public record PostDetail(Long id, PostType type, String title, String description, String privateDetails,
                             Option category, Option zone, LocalDate incidentDate, PostStatus status, boolean hidden,
                             String authorName, boolean mine, boolean canModerate, boolean canClaim, Long myClaimId,
                             Long claimCount, List<ImageRef> images, List<QuestionRef> questions, Instant createdAt,
                             Instant resolvedAt) {
    }

    public record CloseRequest(@Size(max = 500, message = "Máximo 500 caracteres") String reason) {
    }
}
