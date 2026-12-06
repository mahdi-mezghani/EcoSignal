package ecosignal.rmi;

import ecosignal.domain.Incident;
import ecosignal.domain.Intervention;
import ecosignal.domain.InterventionStatus;
import ecosignal.domain.ObservationCategory;
import ecosignal.domain.Organization;
import ecosignal.domain.OrganizationMembership;
import ecosignal.domain.OrganizationRole;
import ecosignal.domain.User;
import ecosignal.persistence.DatabaseConnection;
import ecosignal.persistence.IncidentRepository;
import ecosignal.persistence.InterventionRepository;
import ecosignal.persistence.OrganizationMembershipRepository;
import ecosignal.persistence.OrganizationRepository;
import ecosignal.persistence.UserRepository;
import ecosignal.service.InterventionService;
import org.junit.jupiter.api.Test;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InterventionRemoteIntegrationTest {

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
    void shouldUpdateInterventionStatusThroughRemoteStub() throws Exception {
        withAssignedIntervention((remote, interventionId) -> {
            remote.updateStatus(interventionId, InterventionStatus.IN_PROGRESS);
            assertPersistedStatus(
                    interventionId,
                    InterventionStatus.IN_PROGRESS
            );

            remote.updateStatus(
                    interventionId,
                    InterventionStatus.PENDING_VERIFICATION
            );
            assertPersistedStatus(
                    interventionId,
                    InterventionStatus.PENDING_VERIFICATION
            );
        });
    }

    @Test
    void shouldRejectInvalidTransitionWithoutChangingPersistedStatus()
            throws Exception {

        withAssignedIntervention((remote, interventionId) -> {
            remote.updateStatus(interventionId, InterventionStatus.IN_PROGRESS);
            remote.updateStatus(
                    interventionId,
                    InterventionStatus.PENDING_VERIFICATION
            );

            RemoteException failure = assertThrows(
                    RemoteException.class,
                    () -> remote.updateStatus(
                            interventionId,
                            InterventionStatus.IN_PROGRESS
                    )
            );
            assertTrue(
                    hasCause(failure, IllegalStateException.class),
                    "Invalid domain transitions should be wrapped as RemoteException."
            );
            assertPersistedStatus(
                    interventionId,
                    InterventionStatus.PENDING_VERIFICATION
            );
        });
    }

    @Test
    void shouldReturnInterventionsThroughRemoteStub() throws Exception {
        withAssignedIntervention((remote, interventionId) -> {
            Intervention expected = interventionRepository.findById(interventionId)
                    .orElseThrow(() ->
                            new AssertionError("Intervention was not found.")
                    );

            Intervention returned = remote.getAllInterventions().stream()
                    .filter(intervention ->
                            interventionId.equals(intervention.getId())
                    )
                    .findFirst()
                    .orElseThrow(() ->
                            new AssertionError(
                                    "Remote list did not contain the intervention."
                            )
                    );

            assertNotSame(expected, returned);
            assertEquals(expected.getId(), returned.getId());
            assertEquals(expected.getIncidentId(), returned.getIncidentId());
            assertEquals(
                    expected.getOrganizationId(),
                    returned.getOrganizationId()
            );
            assertEquals(
                    expected.getAssignedAgentId(),
                    returned.getAssignedAgentId()
            );
            assertEquals(expected.getDescription(), returned.getDescription());
            assertEquals(expected.getStatus(), returned.getStatus());
            assertEquals(expected.getCreatedAt(), returned.getCreatedAt());
            assertEquals(expected.getStartedAt(), returned.getStartedAt());
            assertEquals(expected.getCompletedAt(), returned.getCompletedAt());
        });
    }

    private void withAssignedIntervention(RemoteStatusAction action)
            throws Exception {

        TestRecords records = new TestRecords();
        InterventionRemoteImpl remoteObject = null;

        try {
            try (Connection connection = DatabaseConnection.getConnection()) {
                assertValidationDatabase(connection);
            }

            try {
                remoteObject = new InterventionRemoteImpl();
            } catch (RemoteException exception) {
                throw new AssertionError(
                        "Could not export InterventionRemoteImpl on port 1102. "
                                + "Ensure no EcoSignal server is already using that port.",
                        exception
                );
            }

            InterventionRemote remote =
                    (InterventionRemote) UnicastRemoteObject.toStub(
                            (Remote) remoteObject
                    );

            User fieldAgent = findDemoFieldAgent();
            Organization organization = findDemoOrganization();
            Long fieldAgentId = fieldAgent.getId();
            Long organizationId = organization.getId();

            assertTrue(
                    membershipRepository.findByOrganizationId(organizationId)
                            .stream()
                            .anyMatch((OrganizationMembership membership) ->
                                    membership.getUserId().equals(fieldAgentId)
                                            && membership.isActive()
                                            && membership.getRole()
                                            == OrganizationRole.FIELD_AGENT
                            ),
                    "The demo field agent must have an active FIELD_AGENT membership."
            );

            Incident incident = incidentRepository.save(
                    new Incident(ObservationCategory.WASTE_ACCUMULATION)
            );
            records.incidentId = incident.getId();
            assertNotNull(
                    records.incidentId,
                    "Incident should receive a generated ID."
            );

            Intervention intervention = interventionService.createIntervention(
                    new Intervention(
                            records.incidentId,
                            organizationId,
                            null,
                            "RMI status integration test " + UUID.randomUUID()
                    )
            );
            records.interventionId = intervention.getId();
            assertNotNull(
                    records.interventionId,
                    "Intervention should receive a generated ID."
            );

            interventionService.assignAgent(
                    records.interventionId,
                    fieldAgentId
            );
            assertPersistedStatus(
                    records.interventionId,
                    InterventionStatus.ASSIGNED
            );

            action.run(remote, records.interventionId);
        } finally {
            try {
                if (remoteObject != null) {
                    UnicastRemoteObject.unexportObject(remoteObject, true);
                }
            } finally {
                cleanup(records);
            }
        }
    }

    private User findDemoFieldAgent() throws SQLException {
        List<User> matchingAgents = userRepository.findAll().stream()
                .filter(user -> DEMO_AGENT_USERNAME.equals(user.getUsername()))
                .toList();
        assertEquals(1, matchingAgents.size(), "Expected one demo field agent.");
        User fieldAgent = matchingAgents.get(0);
        assertNotNull(fieldAgent.getId());
        return fieldAgent;
    }

    private Organization findDemoOrganization() throws SQLException {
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
        return organization;
    }

    private void assertPersistedStatus(
            Long interventionId,
            InterventionStatus expectedStatus
    ) throws SQLException {
        Intervention persisted = interventionRepository.findById(interventionId)
                .orElseThrow(() ->
                        new AssertionError("Intervention was not found.")
                );
        assertEquals(expectedStatus, persisted.getStatus());
    }

    private static boolean hasCause(
            Throwable failure,
            Class<? extends Throwable> expectedType
    ) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (expectedType.isInstance(cause)) {
                return true;
            }
        }
        return false;
    }

    private static void cleanup(TestRecords records) throws SQLException {
        if (records.interventionId == null && records.incidentId == null) {
            return;
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            assertValidationDatabase(connection);

            int interventionsDeleted = 0;
            if (records.interventionId != null) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM interventions WHERE id = ?")) {
                    statement.setLong(1, records.interventionId);
                    interventionsDeleted = statement.executeUpdate();
                }
            }

            int incidentsDeleted = 0;
            if (records.incidentId != null) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM incidents WHERE id = ?")) {
                    statement.setLong(1, records.incidentId);
                    incidentsDeleted = statement.executeUpdate();
                }
            }

            if (records.interventionId != null) {
                assertEquals(1, interventionsDeleted);
            }
            if (records.incidentId != null) {
                assertEquals(1, incidentsDeleted);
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

    @FunctionalInterface
    private interface RemoteStatusAction {
        void run(InterventionRemote remote, Long interventionId)
                throws Exception;
    }

    private static final class TestRecords {
        private Long incidentId;
        private Long interventionId;
    }
}
