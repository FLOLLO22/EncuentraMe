package utez.edu.mx.encuentrame.modules.posts;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Pregunta que quien reclama un objeto encontrado debe responder. La respuesta correcta nunca se guarda en texto público. */
@Entity
@Table(name = "verification_questions")
@Getter
@Setter
@NoArgsConstructor
public class VerificationQuestion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id")
    private Post post;

    @Column(nullable = false, length = 200)
    private String question;

    @Column(nullable = false)
    private int position;
}
