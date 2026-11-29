package ecosignal.domain;

import java.io.Serializable;
import java.util.Set;

public enum InterventionStatus implements Serializable {
    CREATED,
    ASSIGNED,
    IN_PROGRESS,
    PENDING_VERIFICATION,
    VERIFIED,
    REJECTED,
    CANCELLED;

    private Set<InterventionStatus> allowedTransitions;
    static {
        CREATED.allowedTransitions=Set.of(ASSIGNED,CANCELLED);
        ASSIGNED.allowedTransitions=Set.of(IN_PROGRESS);
        IN_PROGRESS.allowedTransitions=Set.of(PENDING_VERIFICATION,CANCELLED);
        PENDING_VERIFICATION.allowedTransitions=Set.of(VERIFIED,REJECTED);
        REJECTED.allowedTransitions=Set.of(IN_PROGRESS);
        VERIFIED.allowedTransitions=Set.of();
        CANCELLED.allowedTransitions=Set.of();
    }

    public boolean canTransitionTo(InterventionStatus nextStatus){
        return nextStatus!=null && allowedTransitions.contains(nextStatus);
    }
}
