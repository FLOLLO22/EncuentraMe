package utez.edu.mx.encuentrame.modules.posts;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long> {

    @EntityGraph(attributePaths = {"author", "category", "zone"})
    @Query("""
            select p from Post p
            where p.hidden = false and p.status in :statuses
              and (:type is null or p.type = :type)
              and (:categoryId is null or p.category.id = :categoryId)
              and (:zoneId is null or p.zone.id = :zoneId)
              and (:from is null or p.incidentDate >= :from)
              and (:to is null or p.incidentDate <= :to)
              and (:q is null or lower(p.title) like :q or lower(p.description) like :q)
            """)
    Page<Post> searchPublic(@Param("statuses") Collection<PostStatus> statuses, @Param("type") PostType type,
                            @Param("categoryId") Long categoryId, @Param("zoneId") Long zoneId,
                            @Param("from") LocalDate from, @Param("to") LocalDate to, @Param("q") String q, Pageable pageable);

    @EntityGraph(attributePaths = {"author", "category", "zone"})
    Page<Post> findByAuthorId(Long authorId, Pageable pageable);

    @EntityGraph(attributePaths = {"author", "category", "zone"})
    Page<Post> findByHiddenTrueAndStatusIn(Collection<PostStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"author", "category", "zone"})
    @Query("select p from Post p where p.id = :id")
    Optional<Post> findDetail(@Param("id") Long id);

    /** Bloqueo de fila para serializar cambios de estado (aceptar solicitudes, resolver, moderar). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Post p where p.id = :id")
    Optional<Post> lockById(@Param("id") Long id);

    long countByAuthorIdAndCreatedAtAfter(Long authorId, Instant since);

    @Query("select i from PostImage i where i.id = :id")
    Optional<PostImage> findImage(@Param("id") Long id);
}
