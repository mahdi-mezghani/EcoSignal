package ecosignal.persistence;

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
import ecosignal.service.EvidenceService;
import ecosignal.service.InterventionService;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EvidenceRepositoryTest {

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
    void shouldSubmitAndApproveEvidence() throws Exception {
        Long incidentId = null;
        Long interventionId = null;
        Long evidenceId = null;

        try {
            try (Connection connection = DatabaseConnection.getConnection()) {
                assertValidationDatabase(connection);
            }

            List<User> matchingFieldAgents = userRepository.findAll().stream()
                    .filter(user ->
                            FIELD_AGENT_USERNAME.equals(user.getUsername())
                    )
                    .toList();
            assertEquals(
                    1,
                    matchingFieldAgents.size(),
                    "Expected one demo field agent."
            );
            User fieldAgent = matchingFieldAgents.get(0);
            assertNotNull(fieldAgent.getId());

            List<User> matchingAnalysts = userRepository.findAll().stream()
                    .filter(user -> ANALYST_USERNAME.equals(user.getUsername()))
                    .toList();
            assertEquals(1, matchingAnalysts.size(), "Expected one demo analyst.");
            User analyst = matchingAnalysts.get(0);
            assertNotNull(analyst.getId());

            List<Organization> matchingOrganizations =
                    organizationRepository.findAll().stream()
                            .filter(organization ->
                                    DEMO_ORGANIZATION_NAME.equals(
                                            organization.getName()
                                    )
                            )
                            .toList();
            assertEquals(
                    1,
                    matchingOrganizations.size(),
                    "Expected one demo response organization."
            );
            Organization organization = matchingOrganizations.get(0);
            assertNotNull(organization.getId());

            Long organizationId = organization.getId();
            Long fieldAgentId = fieldAgent.getId();
            Long analystId = analyst.getId();
            List<OrganizationMembership> organizationMemberships =
                    membershipRepository.findByOrganizationId(organizationId);

            List<OrganizationMembership> fieldAgentMemberships =
                    organizationMemberships.stream()
                            .filter(membership ->
                                    membership.getUserId().equals(fieldAgentId)
                                            && membership.isActive()
                                            && membership.getRole()
                                            == OrganizationRole.FIELD_AGENT
                            )
                            .toList();
            assertEquals(
                    1,
                    fieldAgentMemberships.size(),
                    "Expected one active FIELD_AGENT membership."
            );

            List<OrganizationMembership> analystMemberships =
                    organizationMemberships.stream()
                            .filter(membership ->
                                    membership.getUserId().equals(analystId)
                                            && membership.isActive()
                                            && membership.getRole()
                                            == OrganizationRole.ANALYST
                            )
                            .toList();
            assertEquals(
                    1,
                    analystMemberships.size(),
                    "Expected one active ANALYST membership."
            );

            Incident savedIncident = incidentRepository.save(
                    new Incident(ObservationCategory.WASTE_ACCUMULATION)
            );
            incidentId = savedIncident.getId();
            assertNotNull(incidentId, "Incident should receive a generated ID.");

            Intervention intervention = new Intervention(
                    incidentId,
                    organizationId,
                    null,
                    "Evidence approval integration test " + UUID.randomUUID()
            );
            Intervention savedIntervention =
                    interventionService.createIntervention(intervention);
            interventionId = savedIntervention.getId();
            assertNotNull(
                    interventionId,
                    "Intervention should receive a generated ID."
            );

            interventionService.assignAgent(interventionId, fieldAgentId);
            interventionService.updateStatus(
                    interventionId,
                    InterventionStatus.IN_PROGRESS
            );
            interventionService.updateStatus(
                    interventionId,
                    InterventionStatus.PENDING_VERIFICATION
            );

            String evidenceDescription =
                    "Synthetic evidence " + UUID.randomUUID();
            Evidence evidence = new Evidence(
                    interventionId,
                    fieldAgentId,
                    evidenceDescription,
                    "https://example.invalid/evidence/" + UUID.randomUUID()
            );
            Evidence savedEvidence = evidenceService.submitEvidence(evidence);
            evidenceId = savedEvidence.getId();
            assertNotNull(evidenceId, "Evidence should receive a generated ID.");

            evidenceService.reviewEvidence(evidenceId, analystId, true, null);

            Evidence retrievedEvidence = evidenceRepository.findById(evidenceId)
                    .orElseThrow(() ->
                            new AssertionError("Saved evidence was not found.")
                    );
            Intervention retrievedIntervention =
                    interventionRepository.findById(interventionId)
                            .orElseThrow(() ->
                                    new AssertionError(
                                            "Saved intervention was not found."
                                    )
                            );

            assertEquals(evidenceId, retrievedEvidence.getId());
            assertEquals(interventionId, retrievedEvidence.getInterventionId());
            assertEquals(EvidenceStatus.APPROVED, retrievedEvidence.getStatus());
            assertEquals(analystId, retrievedEvidence.getReviewedByUserId());
            assertNotNull(retrievedEvidence.getReviewedAt());
            assertEquals(
                    InterventionStatus.VERIFIED,
                    retrievedIntervention.getStatus()
            );
            assertNotNull(retrievedIntervention.getCompletedAt());
            long savedEvidenceId = evidenceId;
            assertTrue(
                    evidenceRepository.findByInterventionId(interventionId).stream()
                            .anyMatch(item -> item.getId().equals(savedEvidenceId)),
                    "Evidence should appear in results for its intervention."
            );
        } finally {
            if (evidenceId != null || interventionId != null || incidentId != null) {
                try (Connection connection = DatabaseConnection.getConnection()) {
                    assertValidationDatabase(connection);

                    int evidenceDeleted = 0;
                    if (evidenceId != null) {
                        try (PreparedStatement statement = connection.prepareStatement(
                                "DELETE FROM evidence WHERE id = ?")) {
                            statement.setLong(1, evidenceId);
                            evidenceDeleted = statement.executeUpdate();
                        }
                    }

                    int interventionsDeleted = 0;
                    if (interventionId != null) {
                        try (PreparedStatement statement = connection.prepareStatement(
                                "DELETE FROM interventions WHERE id = ?")) {
                            statement.setLong(1, interventionId);
                            interventionsDeleted = statement.executeUpdate();
                        }
                    }

                    int incidentsDeleted = 0;
                    if (incidentId != null) {
                        try (PreparedStatement statement = connection.prepareStatement(
                                "DELETE FROM incidents WHERE id = ?")) {
                            statement.setLong(1, incidentId);
                            incidentsDeleted = statement.executeUpdate();
                        }
                    }

                    if (evidenceId != null) {
                        assertEquals(1, evidenceDeleted);
                    }
                    if (interventionId != null) {
                        assertEquals(1, interventionsDeleted);
                    }
                    if (incidentId != null) {
                        assertEquals(1, incidentsDeleted);
                    }
                }
            }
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
}
