package ecosignal.domain;

import java.io.Serializable;
import java.util.Set;

public enum EvidenceStatus implements Serializable {
    PENDING,
    APPROVED,
    REJECTED;

    private Set<EvidenceStatus> allowedTransitions;

    static{
        PENDING.allowedTransitions=Set.of(APPROVED,REJECTED);
        APPROVED.allowedTransitions=Set.of();
        REJECTED.allowedTransitions=Set.of();
    }

    public boolean canTransitionTo(EvidenceStatus nextStatus){
        return nextStatus!=null && allowedTransitions.contains(nextStatus);
    }
}
