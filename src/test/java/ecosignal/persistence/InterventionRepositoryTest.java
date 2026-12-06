package ecosignal.persistence;

import ecosignal.domain.Incident;
import ecosignal.domain.Intervention;
import ecosignal.domain.InterventionStatus;
import ecosignal.domain.Organization;
import ecosignal.domain.OrganizationMembership;
import ecosignal.domain.OrganizationRole;
import ecosignal.domain.User;
import ecosignal.domain.ObservationCategory;
import ecosignal.service.InterventionService;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InterventionRepositoryTest {

    private static final String DEMO_AGENT_USERNAME = "demo.field-agent";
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
    private final InterventionService interventionService =
            new InterventionService();

    @Test
    void shouldPersistAssignAndRetrieveIntervention() throws Exception {
        Long incidentId = null;
        Long interventionId = null;

        try {
            try (Connection connection = DatabaseConnection.getConnection()) {
                assertValidationDatabase(connection);
            }

            List<User> matchingAgents = userRepository.findAll().stream()
                    .filter(user ->
                            DEMO_AGENT_USERNAME.equals(user.getUsername())
                    )
                    .toList();
            assertEquals(1, matchingAgents.size(), "Expected one demo field agent.");
            User fieldAgent = matchingAgents.get(0);
            assertNotNull(fieldAgent.getId());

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
            boolean hasActiveFieldAgentMembership =
                    membershipRepository.findByOrganizationId(organizationId)
                            .stream()
                            .anyMatch((OrganizationMembership membership) ->
                                    membership.getUserId().equals(fieldAgentId)
                                            && membership.isActive()
                                            && membership.getRole()
                                            == OrganizationRole.FIELD_AGENT
                            );
            assertTrue(
                    hasActiveFieldAgentMembership,
                    "The demo user must have an active FIELD_AGENT membership."
            );

            Incident savedIncident = incidentRepository.save(
                    new Incident(ObservationCategory.WASTE_ACCUMULATION)
            );
            incidentId = savedIncident.getId();
            assertNotNull(incidentId, "Incident should receive a generated ID.");

            String description =
                    "Integration test intervention " + UUID.randomUUID();
            Intervention intervention = new Intervention(
                    incidentId,
                    organizationId,
                    null,
                    description
            );
            Intervention savedIntervention =
                    interventionService.createIntervention(intervention);
            interventionId = savedIntervention.getId();
            assertNotNull(
                    interventionId,
                    "Intervention should receive a generated ID."
            );

            interventionService.assignAgent(interventionId, fieldAgentId);

            Intervention retrieved = interventionRepository.findById(interventionId)
                    .orElseThrow(() ->
                            new AssertionError("Saved intervention was not found.")
                    );

            assertEquals(incidentId, retrieved.getIncidentId());
            assertEquals(organizationId, retrieved.getOrganizationId());
            assertEquals(fieldAgentId, retrieved.getAssignedAgentId());
            assertEquals(description, retrieved.getDescription());
            assertEquals(InterventionStatus.ASSIGNED, retrieved.getStatus());

            long savedInterventionId = interventionId;
            assertTrue(
                    interventionRepository.findByIncidentId(incidentId).stream()
                            .anyMatch(item ->
                                    item.getId().equals(savedInterventionId)
                            ),
                    "Intervention should appear in results for its incident."
            );
            assertTrue(
                    interventionRepository.findByOrganizationId(organizationId)
                            .stream()
                            .anyMatch(item ->
                                    item.getId().equals(savedInterventionId)
                            ),
                    "Intervention should appear in results for its organization."
            );
        } finally {
            if (interventionId != null || incidentId != null) {
                try (Connection connection = DatabaseConnection.getConnection()) {
                    assertValidationDatabase(connection);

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

    @Test
    void shouldFindAllInterventionsWithMappedFieldsAndDescendingCreatedAt()
            throws Exception {
        Long incidentId = null;
        List<Long> interventionIds = new ArrayList<>();
        String marker = "findAll intervention " + UUID.randomUUID();

        try {
            try (Connection connection = DatabaseConnection.getConnection()) {
                assertValidationDatabase(connection);
            }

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
            Long organizationId = matchingOrganizations.get(0).getId();
            assertNotNull(organizationId);

            List<User> matchingAgents = userRepository.findAll().stream()
                    .filter(user -> DEMO_AGENT_USERNAME.equals(user.getUsername()))
                    .toList();
            assertEquals(1, matchingAgents.size(), "Expected one demo field agent.");
            Long agentId = matchingAgents.get(0).getId();
            assertNotNull(agentId);

            Incident savedIncident = incidentRepository.save(
                    new Incident(ObservationCategory.WASTE_ACCUMULATION)
            );
            incidentId = savedIncident.getId();
            assertNotNull(incidentId, "Incident should receive a generated ID.");

            Instant earlierCreatedAt = Instant.parse("2025-01-01T00:00:00Z");
            Instant laterCreatedAt = Instant.parse("2025-01-02T00:00:00Z");
            Intervention earlier = interventionRepository.save(
                    new Intervention(
                            null,
                            incidentId,
                            organizationId,
                            null,
                            marker + " earlier",
                            InterventionStatus.CREATED,
                            earlierCreatedAt,
                            null,
                            null
                    )
            );
            assertNotNull(
                    earlier.getId(),
                    "Intervention should receive a generated ID."
            );
            interventionIds.add(earlier.getId());

            Intervention later = interventionRepository.save(
                    new Intervention(
                            null,
                            incidentId,
                            organizationId,
                            agentId,
                            marker + " later",
                            InterventionStatus.ASSIGNED,
                            laterCreatedAt,
                            null,
                            null
                    )
            );
            assertNotNull(
                    later.getId(),
                    "Intervention should receive a generated ID."
            );
            interventionIds.add(later.getId());

            List<Intervention> matchingInterventions =
                    interventionRepository.findAll().stream()
                            .filter(intervention ->
                                    intervention.getDescription()
                                            .startsWith(marker)
                            )
                            .toList();

            assertEquals(2, matchingInterventions.size());
            assertEquals(later.getId(), matchingInterventions.get(0).getId());
            assertEquals(earlier.getId(), matchingInterventions.get(1).getId());

            Intervention mappedLater = matchingInterventions.get(0);
            assertEquals(incidentId, mappedLater.getIncidentId());
            assertEquals(organizationId, mappedLater.getOrganizationId());
            assertEquals(agentId, mappedLater.getAssignedAgentId());
            assertEquals(marker + " later", mappedLater.getDescription());
            assertEquals(InterventionStatus.ASSIGNED, mappedLater.getStatus());
            assertEquals(laterCreatedAt, mappedLater.getCreatedAt());
            assertNull(mappedLater.getStartedAt());
            assertNull(mappedLater.getCompletedAt());

            Intervention mappedEarlier = matchingInterventions.get(1);
            assertNull(mappedEarlier.getAssignedAgentId());
            assertEquals(InterventionStatus.CREATED, mappedEarlier.getStatus());
            assertEquals(earlierCreatedAt, mappedEarlier.getCreatedAt());
        } finally {
            if (!interventionIds.isEmpty() || incidentId != null) {
                try (Connection connection = DatabaseConnection.getConnection()) {
                    assertValidationDatabase(connection);

                    for (Long interventionId : interventionIds) {
                        try (PreparedStatement statement =
                                     connection.prepareStatement(
                                             "DELETE FROM interventions WHERE id = ?"
                                     )) {
                            statement.setLong(1, interventionId);
                            assertEquals(1, statement.executeUpdate());
                        }
                    }

                    if (incidentId != null) {
                        try (PreparedStatement statement =
                                     connection.prepareStatement(
                                             "DELETE FROM incidents WHERE id = ?"
                                     )) {
                            statement.setLong(1, incidentId);
                            assertEquals(1, statement.executeUpdate());
                        }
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
