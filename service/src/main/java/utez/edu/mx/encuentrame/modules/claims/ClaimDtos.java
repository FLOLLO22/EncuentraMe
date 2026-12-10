package utez.edu.mx.encuentrame.modules.claims;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import utez.edu.mx.encuentrame.modules.posts.PostStatus;
import utez.edu.mx.encuentrame.modules.posts.PostType;

import java.time.Instant;
import java.util.List;

public final class ClaimDtos {
    private ClaimDtos() {
    }

    public record AnswerRequest(@NotNull Long questionId,
                                @NotBlank(message = "Responde todas las preguntas") @Size(max = 500, message = "Máximo 500 caracteres") String answer) {
    }

    public record ClaimRequest(
            @NotBlank(message = "Describe por qué el objeto es tuyo o dónde lo encontraste")
            @Size(min = 15, max = 1000, message = "Entre 15 y 1000 caracteres") String statement,
            @Size(max = 3) List<@Valid AnswerRequest> answers) {
    }

    public record DecisionRequest(@Size(max = 500, message = "Máximo 500 caracteres") String note) {
    }

    public record MessageRequest(@NotBlank(message = "Escribe un mensaje") @Size(max = 1000, message = "Máximo 1000 caracteres") String body) {
    }

    public record AnswerView(String question, String answer) {
    }

    public record ClaimSummary(Long id, Long postId, String postTitle, PostType postType, PostStatus postStatus,
                               String claimantName, ClaimStatus status, Instant createdAt) {
    }

    /** postPrivateDetails solo se incluye para el autor del anuncio y la moderación (para comparar con las respuestas). */
    public record ClaimDetail(Long id, Long postId, String postTitle, PostType postType, PostStatus postStatus,
                              String postPrivateDetails, String claimantName, String authorName, ClaimStatus status,
                              String statement, List<AnswerView> answers, String decisionNote, Instant decidedAt,
                              Instant createdAt, String myRole, boolean canDecide, boolean canWithdraw,
                              boolean canMessage) {
    }

    public record MessageView(Long id, String senderName, boolean mine, String senderRole, String body, Instant createdAt) {
    }
}
