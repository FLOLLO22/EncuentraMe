package utez.edu.mx.encuentrame.modules.moderation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModerationActionRepository extends JpaRepository<ModerationAction, Long> {
    @EntityGraph(attributePaths = "actor")
    Page<ModerationAction> findAllBy(Pageable pageable);
}
