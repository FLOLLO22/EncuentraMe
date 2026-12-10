package utez.edu.mx.encuentrame.modules.moderation;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import utez.edu.mx.encuentrame.modules.users.UserRepository;
import utez.edu.mx.encuentrame.security.CurrentUser;

@Component
@RequiredArgsConstructor
public class ModerationLog {
    private final ModerationActionRepository repository;
    private final UserRepository users;
    private final CurrentUser currentUser;

    public void record(String action, String targetType, Long targetId, String reason) {
        save(action, targetType, targetId, reason, currentUser.id());
    }

    public void recordSystem(String action, String targetType, Long targetId, String reason) {
        save(action, targetType, targetId, reason, null);
    }

    private void save(String action, String targetType, Long targetId, String reason, Long actorId) {
        ModerationAction a = new ModerationAction();
        a.setActor(actorId == null ? null : users.getReferenceById(actorId));
        a.setAction(action);
        a.setTargetType(targetType);
        a.setTargetId(targetId);
        a.setReason(reason == null || reason.isBlank() ? null : reason.trim());
        repository.save(a);
    }
}
