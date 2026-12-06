package ecosignal.service;

import ecosignal.domain.Evidence;
import ecosignal.domain.EvidenceStatus;
import ecosignal.domain.Incident;
import ecosignal.domain.Intervention;
import ecosignal.domain.InterventionStatus;
import ecosignal.domain.ObservationCategory;
import ecosignal.domain.Organization;
import ecosignal.domain.OrganizationMembership;
import ecosignal.domain.OrganizationRole;
import ecosignal.domain.User;
import ecosignal.persistence.DatabaseConnection;
import ecosignal.persistence.EvidenceRepository;
import ecosignal.persistence.IncidentRepository;
import ecosignal.persistence.InterventionRepository;
import ecosignal.persistence.OrganizationMembershipRepository;
import ecosignal.persistence.OrganizationRepository;
import ecosignal.persistence.UserRepository;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EvidenceServiceRejectionIntegrationTest {

    private static final String FIELD_AGENT_USERNAME = "demo.field-agent";
    private static final String ANALYST_USERNAME = "demo.analyst";
    private static final String DEMO_ORGANIZATION_NAME =
            "EcoSignal Demo Response Organization";

    private final UserRepository userRepository = new UserRepository();
    private final OrganizationRepository organizationRepository =
            new OrganizationRepository();
    private final OrganizationMembershipRepository membershipRepository =
            new OrganizationMembershipRepository();
    private final IncidentRepository incidentRepository =
            new IncidentRepository();
    private final InterventionRepository interventionRepository =
            new InterventionRepository();
    private final EvidenceRepository evidenceRepository =
            new EvidenceRepository();
    private final InterventionService interventionService =
            new InterventionService();
    private final EvidenceService evidenceService = new EvidenceService();

    @Test
    void rejectingEvidenceUpdatesEvidenceAndResumesIntervention()
            throws Exception {

        TestRecords records = new TestRecords();
        String rejectionComment = "Please submit clearer evidence.";

        try {
            createPendingEvidence(records);

            evidenceService.reviewEvidence(
                    records.evidenceId,
                    records.analystId,
                    false,
                    rejectionComment
            );

            Evidence reviewedEvidence = evidenceRepository
                    .findById(records.evidenceId)
                    .orElseThrow(() ->
                            new AssertionError("Evidence was not found.")
                    );
            Intervention reviewedIntervention = interventionRepository
                    .findById(records.interventionId)
                    .orElseThrow(() ->
                            new AssertionError("Intervention was not found.")
                    );

            assertEquals(EvidenceStatus.REJECTED, reviewedEvidence.getStatus());
            assertEquals(
                    records.analystId,
                    reviewedEvidence.getReviewedByUserId()
            );
            assertNotNull(reviewedEvidence.getReviewedAt());
            assertEquals(rejectionComment, reviewedEvidence.getReviewComment());
            assertEquals(
                    InterventionStatus.IN_PROGRESS,
                    reviewedIntervention.getStatus()
            );
        } finally {
            cleanup(records);
        }
    }

    @Test
    void failedInterventionUpdateRollsBackEvidenceReview() throws Exception {

        TestRecords records = new TestRecords();
        String rejectionComment = "Please submit clearer evidence.";
        boolean[] interventionUpdateAttempted = {false};
        InterventionRepository failingInterventionRepository =
                new InterventionRepository() {
                    @Override
                    public boolean update(
                            Intervention intervention,
                            Connection connection
                    ) throws SQLException {
                        interventionUpdateAttempted[0] = true;
                        throw new SQLException(
                                "Injected intervention update failure."
                        );
                    }
                };
        EvidenceService failingEvidenceService = new EvidenceService(
                evidenceRepository,
                failingInterventionRepository,
                membershipRepository
        );

        try {
            createPendingEvidence(records);

            SQLException failure = assertThrows(
                    SQLException.class,
                    () -> failingEvidenceService.reviewEvidence(
                            records.evidenceId,
                            records.analystId,
                            false,
                            rejectionComment
                    )
            );
            assertEquals(
                    "Injected intervention update failure.",
                    failure.getMessage()
            );
            assertTrue(
                    interventionUpdateAttempted[0],
                    "Intervention update should be attempted after evidence update."
            );

            Evidence unchangedEvidence = evidenceRepository
                    .findById(records.evidenceId)
                    .orElseThrow(() ->
                            new AssertionError("Evidence was not found.")
                    );
            Intervention unchangedIntervention = interventionRepository
                    .findById(records.interventionId)
                    .orElseThrow(() ->
                            new AssertionError("Intervention was not found.")
                    );

            assertEquals(EvidenceStatus.PENDING, unchangedEvidence.getStatus());
            assertNull(unchangedEvidence.getReviewedByUserId());
            assertNull(unchangedEvidence.getReviewedAt());
            assertNull(unchangedEvidence.getReviewComment());
            assertEquals(
                    InterventionStatus.PENDING_VERIFICATION,
                    unchangedIntervention.getStatus()
            );
        } finally {
            cleanup(records);
        }
    }

    private void createPendingEvidence(TestRecords records) throws Exception {
        try (Connection connection = DatabaseConnection.getConnection()) {
            assertValidationDatabase(connection);
        }

        User fieldAgent = findExactlyOneUser(FIELD_AGENT_USERNAME);
        User analyst = findExactlyOneUser(ANALYST_USERNAME);
        Organization organization = findExactlyOneOrganization();
        records.fieldAgentId = fieldAgent.getId();
        records.analystId = analyst.getId();
        Long organizationId = organization.getId();

        List<OrganizationMembership> memberships =
                membershipRepository.findByOrganizationId(organizationId);
        assertEquals(
                1L,
                memberships.stream()
                        .filter(membership ->
                                membership.getUserId().equals(records.fieldAgentId)
                                        && membership.isActive()
                                        && membership.getRole()
                                        == OrganizationRole.FIELD_AGENT
                        )
                        .count(),
                "Expected one active FIELD_AGENT membership."
        );
        assertEquals(
                1L,
                memberships.stream()
                        .filter(membership ->
                                membership.getUserId().equals(records.analystId)
                                        && membership.isActive()
                                        && membership.getRole()
                                        == OrganizationRole.ANALYST
                        )
                        .count(),
                "Expected one active ANALYST membership."
        );

        Incident incident = incidentRepository.save(
                new Incident(ObservationCategory.WASTE_ACCUMULATION)
        );
        records.incidentId = incident.getId();
        assertNotNull(records.incidentId, "Incident should have a generated ID.");

        Intervention intervention = interventionService.createIntervention(
                new Intervention(
                        records.incidentId,
                        organizationId,
                        null,
                        "Evidence rejection integration test " + UUID.randomUUID()
                )
        );
        records.interventionId = intervention.getId();
        assertNotNull(
                records.interventionId,
                "Intervention should have a generated ID."
        );

        interventionService.assignAgent(
                records.interventionId,
                records.fieldAgentId
        );
        interventionService.updateStatus(
                records.interventionId,
                InterventionStatus.IN_PROGRESS
        );
        interventionService.updateStatus(
                records.interventionId,
                InterventionStatus.PENDING_VERIFICATION
        );

        Evidence evidence = evidenceService.submitEvidence(
                new Evidence(
                        records.interventionId,
                        records.fieldAgentId,
                        "Evidence rejection test " + UUID.randomUUID(),
                        "https://example.invalid/evidence/" + UUID.randomUUID()
                )
        );
        records.evidenceId = evidence.getId();
        assertNotNull(records.evidenceId, "Evidence should have a generated ID.");
    }

    private User findExactlyOneUser(String username) throws SQLException {
        List<User> matches = userRepository.findAll().stream()
                .filter(user -> username.equals(user.getUsername()))
                .toList();
        assertEquals(1, matches.size(), "Expected one user: " + username);
        assertNotNull(matches.get(0).getId());
        return matches.get(0);
    }

    private Organization findExactlyOneOrganization() throws SQLException {
        List<Organization> matches = organizationRepository.findAll().stream()
                .filter(organization ->
                        DEMO_ORGANIZATION_NAME.equals(organization.getName())
                )
                .toList();
        assertEquals(1, matches.size(), "Expected one demo organization.");
        assertNotNull(matches.get(0).getId());
        return matches.get(0);
    }

    private static void cleanup(TestRecords records) throws SQLException {
        if (records.evidenceId == null
                && records.interventionId == null
                && records.incidentId == null) {
            return;
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            assertValidationDatabase(connection);

            int evidenceDeleted = records.evidenceId == null
                    ? 0
                    : deleteById(connection, "evidence", records.evidenceId);
            int interventionDeleted = records.interventionId == null
                    ? 0
                    : deleteById(
                            connection,
                            "interventions",
                            records.interventionId
                    );
            int incidentDeleted = records.incidentId == null
                    ? 0
                    : deleteById(connection, "incidents", records.incidentId);

            if (records.evidenceId != null) {
                assertEquals(1, evidenceDeleted);
            }
            if (records.interventionId != null) {
                assertEquals(1, interventionDeleted);
            }
            if (records.incidentId != null) {
                assertEquals(1, incidentDeleted);
            }
        }
    }

    private static int deleteById(
            Connection connection,
            String table,
            Long id
    ) throws SQLException {
        String sql = "DELETE FROM " + table + " WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            return statement.executeUpdate();
        }
    }

    private static void assertValidationDatabase(Connection connection)
            throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("SELECT current_database()");
             ResultSet resultSet = statement.executeQuery()) {
            assertTrue(resultSet.next(), "Database identity query returned no row.");
            assertEquals(
                    "ecosignal_validation",
                    resultSet.getString(1),
                    "Refusing to write outside ecosignal_validation."
            );
        }
    }

    private static final class TestRecords {
        private Long incidentId;
        private Long interventionId;
        private Long evidenceId;
        private Long fieldAgentId;
        private Long analystId;
    }
}
