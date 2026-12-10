package utez.edu.mx.encuentrame.modules.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface EmailTokenRepository extends JpaRepository<EmailToken, Long> {
    @Query("select t from EmailToken t join fetch t.user where t.tokenHash = :hash and t.type = :type")
    Optional<EmailToken> findByHash(@Param("hash") String hash, @Param("type") EmailToken.Type type);

    @Modifying
    @Query("update EmailToken t set t.usedAt = :now where t.user.id = :userId and t.type = :type and t.usedAt is null")
    int invalidateAll(@Param("userId") Long userId, @Param("type") EmailToken.Type type, @Param("now") Instant now);
}
