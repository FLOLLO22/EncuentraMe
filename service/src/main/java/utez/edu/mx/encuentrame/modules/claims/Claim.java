package utez.edu.mx.encuentrame.modules.claims;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import utez.edu.mx.encuentrame.kernel.BaseEntity;
import utez.edu.mx.encuentrame.modules.posts.Post;
import utez.edu.mx.encuentrame.modules.users.User;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Solicitud privada de recuperación: solo la ven el solicitante, el autor del anuncio y la moderación. */
@Entity
@Table(name = "claims")
@Getter
@Setter
@NoArgsConstructor
public class Claim extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", updatable = false)
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claimant_id", updatable = false)
    private User claimant;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ClaimStatus status = ClaimStatus.PENDING;

    @Column(nullable = false, length = 1000, updatable = false)
    private String statement;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by")
    private User decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "decision_note", length = 500)
    private String decisionNote;

    @OneToMany(mappedBy = "claim", cascade = CascadeType.PERSIST)
    private List<ClaimAnswer> answers = new ArrayList<>();
}
