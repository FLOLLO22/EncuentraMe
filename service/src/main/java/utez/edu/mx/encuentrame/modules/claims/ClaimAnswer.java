package utez.edu.mx.encuentrame.modules.claims;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import utez.edu.mx.encuentrame.modules.posts.VerificationQuestion;

@Entity
@Table(name = "claim_answers")
@Getter
@Setter
@NoArgsConstructor
public class ClaimAnswer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id")
    private Claim claim;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id")
    private VerificationQuestion question;

    @Column(nullable = false, length = 500)
    private String answer;
}
