package utez.edu.mx.encuentrame.modules.moderation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface ReportRepository extends JpaRepository<Report, Long> {
    boolean existsByPostIdAndReporterId(Long postId, Long reporterId);

    long countByPostIdAndStatus(Long postId, Report.Status status);

    long countByReporterIdAndCreatedAtAfter(Long reporterId, Instant since);

    List<Report> findByPostIdAndStatus(Long postId, Report.Status status);

    @EntityGraph(attributePaths = {"post", "post.author", "reporter"})
    Page<Report> findByStatus(Report.Status status, Pageable pageable);
}
