package ecosignal.service;

import ecosignal.domain.Intervention;
import ecosignal.domain.InterventionStatus;
import ecosignal.persistence.IncidentRepository;
import ecosignal.persistence.InterventionRepository;
import ecosignal.persistence.OrganizationMembershipRepository;
import ecosignal.persistence.OrganizationRepository;

import java.sql.SQLException;
import java.util.List;

public class InterventionService {

    private final InterventionRepository interventionRepository;
    private final IncidentRepository incidentRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMembershipRepository membershipRepository;

    public InterventionService() {
        this.interventionRepository = new InterventionRepository();
        this.incidentRepository = new IncidentRepository();
        this.organizationRepository = new OrganizationRepository();
        this.membershipRepository = new OrganizationMembershipRepository();
    }

    public Intervention createIntervention(Intervention intervention)
            throws SQLException {

        if (intervention == null) {
            throw new IllegalArgumentException("Intervention cannot be null.");
        }

        if (incidentRepository.findById(intervention.getIncidentId()).isEmpty()) {
            throw new IllegalArgumentException("Incident does not exist.");
        }

        if (organizationRepository.findById(
                intervention.getOrganizationId()).isEmpty()) {
            throw new IllegalArgumentException("Organization does not exist.");
        }

        return interventionRepository.save(intervention);
    }

    public List<Intervention> getAllInterventions() throws SQLException {
        return interventionRepository.findAll();
    }

    public void assignAgent(Long interventionId, Long agentId)
            throws SQLException {

        Intervention intervention = interventionRepository.findById(interventionId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Intervention does not exist.")
                );

        boolean isMember = membershipRepository
                .findByOrganizationId(intervention.getOrganizationId())
                .stream()
                .anyMatch(membership ->
                        membership.getUserId().equals(agentId)
                                && membership.isActive()
                                && membership.getRole().name().equals("FIELD_AGENT")
                );

        if (!isMember) {
            throw new IllegalArgumentException(
                    "Agent must be an active field agent of this organization."
            );
        }

        intervention.assignTo(agentId);
        interventionRepository.update(intervention);
    }

    public void updateStatus(Long interventionId, InterventionStatus newStatus)
            throws SQLException {

        Intervention intervention = interventionRepository.findById(interventionId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Intervention does not exist.")
                );

        switch (newStatus) {
            case IN_PROGRESS -> intervention.start();
            case PENDING_VERIFICATION -> intervention.submitForVerification();
            case VERIFIED -> intervention.verify();
            case REJECTED -> intervention.reject();
            case CANCELLED -> intervention.cancel();
            default -> throw new IllegalArgumentException(
                    "Unsupported intervention status transition."
            );
        }

        interventionRepository.update(intervention);
    }
}