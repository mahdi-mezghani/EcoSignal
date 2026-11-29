package ecosignal.domain;

import java.io.Serializable;
import java.util.Set;

public enum IncidentStatus implements Serializable {

    REPORTED,
    UNDER_REVIEW,
    ASSIGNED,
    IN_PROGRESS,
    PENDING_VERIFICATION,
    RESOLVED,
    REJECTED,
    CANCELLED,
    REOPENED;

    private Set<IncidentStatus> allowedTransitions;

    static {
        REPORTED.allowedTransitions = Set.of(UNDER_REVIEW);
        UNDER_REVIEW.allowedTransitions = Set.of(ASSIGNED, REJECTED);
        ASSIGNED.allowedTransitions = Set.of(IN_PROGRESS, CANCELLED);
        IN_PROGRESS.allowedTransitions = Set.of(PENDING_VERIFICATION, CANCELLED);
        PENDING_VERIFICATION.allowedTransitions = Set.of(RESOLVED, IN_PROGRESS);
        RESOLVED.allowedTransitions = Set.of(REOPENED);
        REJECTED.allowedTransitions = Set.of();
        CANCELLED.allowedTransitions = Set.of();
        REOPENED.allowedTransitions = Set.of(UNDER_REVIEW);
    }

    public boolean canTransitionTo(IncidentStatus nextStatus) {
        return nextStatus!=null && allowedTransitions.contains(nextStatus);
    }
}