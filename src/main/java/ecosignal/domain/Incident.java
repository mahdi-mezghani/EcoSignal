package ecosignal.domain;

import java.io.Serializable;
import java.time.Instant;
import java.util.*;

import static ecosignal.domain.IncidentStatus.*;

public class Incident implements Serializable {
    private Long id;
    private ObservationCategory category;
    private List<Observation> observations;
    private IncidentStatus status;
    private Instant createdAt;

    public Incident(ObservationCategory category){
        Objects.requireNonNull(category);

        this.category = category;
        this.observations = new ArrayList<>();
        this.status = IncidentStatus.REPORTED;
        this.createdAt=Instant.now();
    }
    public Incident(
            Long id,
            ObservationCategory category,
            IncidentStatus status,
            Instant createdAt
    ) {
        this(category);
        this.id = id;
        this.status = Objects.requireNonNull(status);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public void addObservation(Observation observation){

        Objects.requireNonNull(observation);
        if (observation.getCategory() != this.category) {
            throw new IllegalArgumentException("Observation category mismatch");
        }

        boolean alreadyExists = observations.stream()
                .anyMatch(existing ->
                        existing == observation ||
                                (observation.getId() != null &&
                                        observation.getId().equals(existing.getId()))
                );

        if (alreadyExists){
            throw new IllegalArgumentException("observation already belongs to this incident");
        }
        observations.add(observation);
    }

    public void transitionTo(IncidentStatus newStatus) {

        Objects.requireNonNull(newStatus);

        if (!this.status.canTransitionTo(newStatus)) {
            throw new IllegalStateException("Invalid incident status transition");
        }

        this.status = newStatus;
    }

    public List<Observation> getObservations() {
        return Collections.unmodifiableList(observations);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Long getId() {
        return id;
    }

    public ObservationCategory getCategory() {
        return category;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public void setId(Long id) {
        this.id = id;
    }
}
