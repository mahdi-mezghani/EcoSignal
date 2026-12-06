package ecosignal.rmi;

import ecosignal.domain.Evidence;
import ecosignal.domain.EvidenceStatus;
import ecosignal.domain.Incident;
import ecosignal.domain.Intervention;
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
import ecosignal.service.EvidenceService;
import ecosignal.service.InterventionService;
import org.junit.jupiter.api.Test;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EvidenceRemoteIntegrationTest {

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
    private final EvidenceRepository evidenceRepository =
            new EvidenceRepository();
    private final InterventionService interventionService =
            new InterventionService();
    private final EvidenceService evidenceService = new EvidenceService();

    @Test
    void shouldReturnEvidenceForInterventionThroughRemoteStub()
            throws Exception {
        TestRecords records = new TestRecords();
        EvidenceRemoteImpl remoteObject = null;

        try {
            try (Connection connection = DatabaseConnection.getConnection()) {
                assertValidationDatabase(connection);
            }

            try {
                remoteObject = new EvidenceRemoteImpl();
            } catch (RemoteException exception) {
                throw new AssertionError(
                        "Could not export EvidenceRemoteImpl on port 1103. "
                                + "Ensure no EcoSignal server is already using that port.",
                        exception
                );
            }

            EvidenceRemote remote =
                    (EvidenceRemote) UnicastRemoteObject.toStub(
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

            String marker = UUID.randomUUID().toString();
            Intervention requestedIntervention = createAssignedIntervention(
                    records,
                    organizationId,
                    fieldAgentId,
                    "Evidence retrieval requested " + marker
            );
            Intervention otherIntervention = createAssignedIntervention(
                    records,
                    organizationId,
                    fieldAgentId,
                    "Evidence retrieval other " + marker
            );
            Intervention emptyIntervention = createAssignedIntervention(
                    records,
                    organizationId,
                    fieldAgentId,
                    "Evidence retrieval empty " + marker
            );

            Instant baseTime = Instant.now().truncatedTo(ChronoUnit.SECONDS);
            Evidence olderEvidence = submitEvidence(
                    records,
                    requestedIntervention.getId(),
                    fieldAgentId,
                    "Older evidence " + marker,
                    baseTime.minusSeconds(2)
            );
            Evidence newerEvidence = submitEvidence(
                    records,
                    requestedIntervention.getId(),
                    fieldAgentId,
                    "Newer evidence " + marker,
                    baseTime.minusSeconds(1)
            );
            Evidence unrelatedEvidence = submitEvidence(
                    records,
                    otherIntervention.getId(),
                    fieldAgentId,
                    "Other intervention evidence " + marker,
                    baseTime
            );

            List<Evidence> returnedEvidence =
                    remote.getEvidenceByInterventionId(
                            requestedIntervention.getId()
                    );

            assertEquals(2, returnedEvidence.size());
            assertEquals(
                    List.of(newerEvidence.getId(), olderEvidence.getId()),
                    returnedEvidence.stream().map(Evidence::getId).toList(),
                    "Evidence should be returned newest first."
            );
            assertFalse(
                    returnedEvidence.stream().anyMatch(evidence ->
                            unrelatedEvidence.getId().equals(evidence.getId())
                    ),
                    "Evidence from another intervention must not be returned."
            );
            assertReturnedFieldsMatchPersistedEvidence(
                    returnedEvidence.get(0),
                    newerEvidence.getId()
            );
            assertReturnedFieldsMatchPersistedEvidence(
                    returnedEvidence.get(1),
                    olderEvidence.getId()
            );
            assertTrue(
                    remote.getEvidenceByInterventionId(
                            emptyIntervention.getId()
                    ).isEmpty(),
                    "An intervention without evidence should return an empty list."
            );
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

    private Intervention createAssignedIntervention(
            TestRecords records,
            Long organizationId,
            Long fieldAgentId,
            String description
    ) throws SQLException {
        Incident incident = incidentRepository.save(
                new Incident(ObservationCategory.WASTE_ACCUMULATION)
        );
        assertNotNull(incident.getId(), "Incident should receive a generated ID.");
        records.incidentIds.add(incident.getId());

        Intervention intervention = interventionService.createIntervention(
                new Intervention(
                        incident.getId(),
                        organizationId,
                        null,
                        description
                )
        );
        assertNotNull(
                intervention.getId(),
                "Intervention should receive a generated ID."
        );
        records.interventionIds.add(intervention.getId());

        interventionService.assignAgent(intervention.getId(), fieldAgentId);
        return intervention;
    }

    private Evidence submitEvidence(
            TestRecords records,
            Long interventionId,
            Long fieldAgentId,
            String description,
            Instant submittedAt
    ) throws SQLException {
        Evidence evidence = new Evidence(
                null,
                interventionId,
                fieldAgentId,
                description,
                "https://example.invalid/evidence/" + UUID.randomUUID(),
                EvidenceStatus.PENDING,
                submittedAt,
                null,
                null,
                null
        );
        Evidence savedEvidence = evidenceService.submitEvidence(evidence);
        assertNotNull(
                savedEvidence.getId(),
                "Evidence should receive a generated ID."
        );
        records.evidenceIds.add(savedEvidence.getId());
        return savedEvidence;
    }

    private void assertReturnedFieldsMatchPersistedEvidence(
            Evidence returned,
            Long evidenceId
    ) throws SQLException {
        Evidence persisted = evidenceRepository.findById(evidenceId)
                .orElseThrow(() ->
                        new AssertionError("Saved evidence was not found.")
                );

        assertNotSame(persisted, returned);
        assertEquals(persisted.getId(), returned.getId());
        assertEquals(persisted.getInterventionId(), returned.getInterventionId());
        assertEquals(
                persisted.getSubmittedByUserId(),
                returned.getSubmittedByUserId()
        );
        assertEquals(persisted.getDescription(), returned.getDescription());
        assertEquals(persisted.getFileUrl(), returned.getFileUrl());
        assertEquals(persisted.getStatus(), returned.getStatus());
        assertEquals(persisted.getSubmittedAt(), returned.getSubmittedAt());
        assertEquals(persisted.getReviewedByUserId(), returned.getReviewedByUserId());
        assertEquals(persisted.getReviewedAt(), returned.getReviewedAt());
        assertEquals(persisted.getReviewComment(), returned.getReviewComment());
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

    private static void cleanup(TestRecords records) throws SQLException {
        if (records.evidenceIds.isEmpty()
                && records.interventionIds.isEmpty()
                && records.incidentIds.isEmpty()) {
            return;
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            assertValidationDatabase(connection);
            deleteCreatedRows(
                    connection,
                    "evidence",
                    records.evidenceIds
            );
            deleteCreatedRows(
                    connection,
                    "interventions",
                    records.interventionIds
            );
            deleteCreatedRows(
                    connection,
                    "incidents",
                    records.incidentIds
            );
        }
    }

    private static void deleteCreatedRows(
            Connection connection,
            String table,
            List<Long> ids
    ) throws SQLException {
        for (Long id : ids) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM " + table + " WHERE id = ?")) {
                statement.setLong(1, id);
                assertEquals(
                        1,
                        statement.executeUpdate(),
                        "Expected to remove the test-created " + table + " row."
                );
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

    private static final class TestRecords {
        private final List<Long> incidentIds = new ArrayList<>();
        private final List<Long> interventionIds = new ArrayList<>();
        private final List<Long> evidenceIds = new ArrayList<>();
    }
}
