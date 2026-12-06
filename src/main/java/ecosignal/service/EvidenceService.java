package ecosignal.service;

import ecosignal.domain.*;
import ecosignal.persistence.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

public class EvidenceService {

    private final EvidenceRepository evidenceRepository;
    private final InterventionRepository interventionRepository;
    private final OrganizationMembershipRepository membershipRepository;

    public EvidenceService() {
        this(
                new EvidenceRepository(),
                new InterventionRepository(),
                new OrganizationMembershipRepository()
        );
    }

    EvidenceService(
            EvidenceRepository evidenceRepository,
            InterventionRepository interventionRepository,
            OrganizationMembershipRepository membershipRepository
    ) {
        this.evidenceRepository = Objects.requireNonNull(evidenceRepository);
        this.interventionRepository =
                Objects.requireNonNull(interventionRepository);
        this.membershipRepository =
                Objects.requireNonNull(membershipRepository);
    }

    public List<Evidence> getEvidenceByInterventionId(Long interventionId)
            throws SQLException {
        return evidenceRepository.findByInterventionId(interventionId);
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
            intervention.reject();
            intervention.resume();
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean originalAutoCommit = connection.getAutoCommit();
            Throwable transactionFailure = null;
            boolean transactionResolved = false;

            try {
                connection.setAutoCommit(false);

                if (!evidenceRepository.updateReview(evidence, connection)) {
                    throw new SQLException(
                            "Updating evidence review failed: evidence was not updated."
                    );
                }
                if (!interventionRepository.update(intervention, connection)) {
                    throw new SQLException(
                            "Updating intervention review failed: intervention was not updated."
                    );
                }

                connection.commit();
                transactionResolved = true;
            } catch (SQLException | RuntimeException failure) {
                transactionFailure = failure;
                try {
                    connection.rollback();
                    transactionResolved = true;
                } catch (SQLException | RuntimeException rollbackFailure) {
                    if (rollbackFailure != failure) {
                        failure.addSuppressed(rollbackFailure);
                    }
                }
                throw failure;
            } finally {
                if (transactionResolved) {
                    try {
                        connection.setAutoCommit(originalAutoCommit);
                    } catch (SQLException | RuntimeException restorationFailure) {
                        if (transactionFailure == null) {
                            throw restorationFailure;
                        }
                        if (restorationFailure != transactionFailure) {
                            transactionFailure.addSuppressed(restorationFailure);
                        }
                    }
                }
            }
        }
    }
}