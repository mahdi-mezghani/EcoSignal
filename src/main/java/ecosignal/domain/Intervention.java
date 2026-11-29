package ecosignal.domain;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

import static ecosignal.domain.InterventionStatus.*;

public class Intervention implements Serializable {
    private Long id;
    private Long incidentId;
    private Long organizationId;
    private Long assignedAgentId;
    private String description;
    private InterventionStatus status;
    private Instant createdAt;
    private Instant startedAt;
    private Instant completedAt;

    public Intervention(Long incidentId, Long organizationId, Long assignedAgentId, String description){
        Objects.requireNonNull(incidentId);
        Objects.requireNonNull(organizationId);
        if (description==null || description.isBlank()){
            throw new IllegalArgumentException("description should not be blank");
        }
        this.incidentId=incidentId;
        this.organizationId=organizationId;
        this.description=description;
        this.assignedAgentId=assignedAgentId;
        this.status=CREATED;
        this.createdAt=Instant.now();
    }

    public Intervention(
            Long id,
            Long incidentId,
            Long organizationId,
            Long assignedAgentId,
            String description,
            InterventionStatus status,
            Instant createdAt,
            Instant startedAt,
            Instant completedAt
    ) {
        this(incidentId, organizationId, assignedAgentId, description);
        this.id = id;
        this.status = Objects.requireNonNull(status);
        this.createdAt = Objects.requireNonNull(createdAt);
        this.startedAt = startedAt;
        this.completedAt = completedAt;
    }

    public void assignTo(Long agentId){
        Objects.requireNonNull(agentId);
        if (!this.status.canTransitionTo(ASSIGNED)){
            throw new IllegalStateException("this intervention cannot be assigned");
        }
        this.assignedAgentId=agentId;
        this.status=ASSIGNED;
    }

    public void start(){
        if (!this.status.canTransitionTo(IN_PROGRESS)){
            throw new IllegalStateException("this intervention cannot be started");
        }
        this.status=IN_PROGRESS;
        this.startedAt=Instant.now();
    }

    public void submitForVerification(){
        if (!this.status.canTransitionTo(PENDING_VERIFICATION)){
            throw new IllegalStateException("this intervention cannot be submitted for verification");
        }
        this.status=PENDING_VERIFICATION;
    }

    public void verify(){
        if(!this.status.canTransitionTo(VERIFIED)){
            throw new IllegalStateException("this intervention cannot be verified");
        }
        this.status = VERIFIED;
        this.completedAt = Instant.now();
    }

    public void reject(){
        if (!this.status.canTransitionTo(REJECTED)){
            throw new IllegalStateException("this intervention cannot be rejected");
        }
        this.status=REJECTED;
    }

    public void resume(){
        if (!this.status.canTransitionTo(IN_PROGRESS)){
            throw new IllegalStateException("this intervention cannot be resumed");
        }
        this.status=IN_PROGRESS;
    }

    public void cancel(){
        if (!this.status.canTransitionTo(CANCELLED)){
            throw new IllegalStateException("this intervention cannot be cancelled");
        }
        this.status = CANCELLED;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getDescription() {
        return description;
    }

    public Long getId() {
        return id;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public InterventionStatus getStatus() {
        return status;
    }

    public Long getAssignedAgentId() {
        return assignedAgentId;
    }

    public Long getIncidentId() {
        return incidentId;
    }

    public Long getOrganizationId() {
        return organizationId;
    }

    public void setId(Long id) {
        this.id = id;
    }
}
