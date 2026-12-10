package utez.edu.mx.encuentrame.modules.claims;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimMessageRepository extends JpaRepository<ClaimMessage, Long> {
    @EntityGraph(attributePaths = "sender")
    List<ClaimMessage> findTop200ByClaimIdOrderByCreatedAtAsc(Long claimId);
}
