package utez.edu.mx.encuentrame.modules.claims;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClaimRepository extends JpaRepository<Claim, Long> {
    @EntityGraph(attributePaths = {"post", "post.author", "claimant", "decidedBy"})
    @Query("select c from Claim c where c.id = :id")
    Optional<Claim> findDetail(@Param("id") Long id);

    @EntityGraph(attributePaths = {"claimant"})
    List<Claim> findByPostIdOrderByCreatedAtDesc(Long postId);

    @EntityGraph(attributePaths = {"post", "post.author"})
    Page<Claim> findByClaimantId(Long claimantId, Pageable pageable);

    List<Claim> findByPostIdAndStatusIn(Long postId, Collection<ClaimStatus> statuses);

    boolean existsByPostIdAndClaimantIdAndStatusIn(Long postId, Long claimantId, Collection<ClaimStatus> statuses);

    Optional<Claim> findFirstByPostIdAndClaimantIdAndStatusIn(Long postId, Long claimantId, Collection<ClaimStatus> statuses);

    boolean existsByPostIdAndStatus(Long postId, ClaimStatus status);

    boolean existsByPostId(Long postId);

    long countByPostIdAndStatusIn(Long postId, Collection<ClaimStatus> statuses);

    long countByClaimantIdAndCreatedAtAfter(Long claimantId, Instant since);
}
