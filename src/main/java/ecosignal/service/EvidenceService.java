package ecosignal.service;

import ecosignal.domain.*;
import ecosignal.persistence.*;

import java.sql.SQLException;
import java.util.Optional;

public class EvidenceService {

    private final EvidenceRepository evidenceRepository;
    private final InterventionRepository interventionRepository;
    private final OrganizationMembershipRepository membershipRepository;

    public EvidenceService() {
        this.evidenceRepository = new EvidenceRepository();
        this.interventionRepository = new InterventionRepository();
        this.membershipRepository = new OrganizationMembershipRepository();
    }

    public Evidence submitEvidence(Evidence evidence) throws SQLException {

        if (evidence == null) {
            throw new IllegalArgumentException("Evidence cannot be null.");
        }

        Intervention intervention = interventionRepository
                .findById(evidence.getInterventionId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Intervention does not exist.")
                );

        if (intervention.getAssignedAgentId() == null ||
                !intervention.getAssignedAgentId()
                        .equals(evidence.getSubmittedByUserId())) {
            throw new IllegalArgumentException(
                    "Only the assigned agent can submit evidence."
            );
        }

        return evidenceRepository.save(evidence);
    }

    public void reviewEvidence(
            Long evidenceId,
            Long reviewerId,
            boolean approved,
            String comment
    ) throws SQLException {

        Evidence evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Evidence does not exist.")
                );

        Intervention intervention = interventionRepository
                .findById(evidence.getInterventionId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Intervention does not exist.")
                );

        if (evidence.getSubmittedByUserId().equals(reviewerId)) {
            throw new IllegalArgumentException(
                    "You cannot review your own evidence."
            );
        }

        boolean authorized = membershipRepository
                .findByOrganizationId(intervention.getOrganizationId())
                .stream()
                .anyMatch(membership ->
                        membership.getUserId().equals(reviewerId)
                                && membership.isActive()
                                && (membership.getRole() == OrganizationRole.ADMIN
                                || membership.getRole() == OrganizationRole.COORDINATOR
                                || membership.getRole() == OrganizationRole.ANALYST)
                );

        if (!authorized) {
            throw new IllegalArgumentException(
                    "Reviewer is not authorized for this organization."
            );
        }

        if (evidence.getStatus() != EvidenceStatus.PENDING) {
            throw new IllegalStateException(
                    "Evidence has already been reviewed."
            );
        }

        if (approved) {
            evidence.approve(reviewerId);
            intervention.verify();
        } else {
            evidence.reject(reviewerId, comment);
            intervention.resume();
        }

        evidenceRepository.updateReview(evidence);
        interventionRepository.update(intervention);
    }
}