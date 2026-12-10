package utez.edu.mx.encuentrame.modules.community;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CommunityRepository extends JpaRepository<Community, Long> {
    default Community current() {
        return findById(Community.ID).orElseThrow(() -> new IllegalStateException("Falta la fila de comunidad"));
    }
}
