package ecosignal.rmi;

import ecosignal.domain.Incident;
import ecosignal.domain.Observation;
import ecosignal.domain.ObservationCategory;
import ecosignal.domain.User;
import ecosignal.persistence.DatabaseConnection;
import ecosignal.persistence.IncidentRepository;
import ecosignal.persistence.ObservationRepository;
import ecosignal.persistence.UserRepository;
import org.junit.jupiter.api.Test;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IncidentWorkflowReadRemoteIntegrationTest {

    private static final String DEMO_OBSERVER_USERNAME = "demo.observer";
    private static final String DEMO_FIELD_AGENT_USERNAME = "demo.field-agent";

    private final ObservationRepository observationRepository =
            new ObservationRepository();
    private final IncidentRepository incidentRepository =
            new IncidentRepository();
    private final UserRepository userRepository = new UserRepository();

    @Test
    void shouldReturnUnassociatedObservationsAndIncidentsThroughRmi()
            throws Exception {
        TestRecords records = new TestRecords();
        ObservationRemoteImpl observationRemoteObject = null;
        IncidentRemoteImpl incidentRemoteObject = null;

        try {
            try (Connection connection = DatabaseConnection.getConnection()) {
                assertValidationDatabase(connection);
            }

            try {
                observationRemoteObject = new ObservationRemoteImpl();
            } catch (RemoteException exception) {
                throw new AssertionError(
                        "Could not export ObservationRemoteImpl on port 1100. "
                                + "Ensure no EcoSignal server is already using that port.",
                        exception
                );
            }

            try {
                incidentRemoteObject = new IncidentRemoteImpl();
            } catch (RemoteException exception) {
                throw new AssertionError(
                        "Could not export IncidentRemoteImpl on port 1101. "
                                + "Ensure no EcoSignal server is already using that port.",
                        exception
                );
            }

            ObservationRemote observationRemote =
                    (ObservationRemote) UnicastRemoteObject.toStub(
                            (Remote) observationRemoteObject
                    );
            IncidentRemote incidentRemote =
                    (IncidentRemote) UnicastRemoteObject.toStub(
                            (Remote) incidentRemoteObject
                    );

            Long observerId = findUserId(DEMO_OBSERVER_USERNAME);
            Long fieldAgentId = findUserId(DEMO_FIELD_AGENT_USERNAME);
            String marker = "incident-workflow-rmi-" + UUID.randomUUID();

            Observation unassociatedObservation = new Observation(
                    observerId,
                    ObservationCategory.WASTE_ACCUMULATION,
                    14.1234,
                    48.4321,
                    marker + "-unassociated"
            );
            Observation firstAssociatedObservation = new Observation(
                    fieldAgentId,
                    ObservationCategory.WASTE_ACCUMULATION,
                    15.1234,
                    49.4321,
                    marker + "-associated-first"
            );
            Observation secondAssociatedObservation = new Observation(
                    observerId,
                    ObservationCategory.WASTE_ACCUMULATION,
                    16.1234,
                    50.4321,
                    marker + "-associated-second"
            );

            records.unassociatedObservationId =
                    observationRepository.save(unassociatedObservation).getId();
            records.firstAssociatedObservationId =
                    observationRepository.save(firstAssociatedObservation).getId();
            records.secondAssociatedObservationId =
                    observationRepository.save(secondAssociatedObservation).getId();
            Incident populatedIncident =
                    new Incident(ObservationCategory.WASTE_ACCUMULATION);
            Incident emptyIncident =
                    new Incident(ObservationCategory.WATER_LEAKAGE);
            records.populatedIncidentId =
                    incidentRepository.save(populatedIncident).getId();
            records.emptyIncidentId =
                    incidentRepository.save(emptyIncident).getId();

            assertNotNull(records.unassociatedObservationId);
            assertNotNull(records.firstAssociatedObservationId);
            assertNotNull(records.secondAssociatedObservationId);
            assertNotNull(records.populatedIncidentId);
            assertNotNull(records.emptyIncidentId);
            assertTrue(
                    incidentRepository.associateObservation(
                            records.populatedIncidentId,
                            records.firstAssociatedObservationId
                    )
            );
            assertTrue(
                    incidentRepository.associateObservation(
                            records.populatedIncidentId,
                            records.secondAssociatedObservationId
                    )
            );

            List<Observation> returnedUnassociated =
                    observationRemote.getUnassociatedObservations();
            Long savedUnassociatedObservationId =
                    records.unassociatedObservationId;
            Long savedFirstAssociatedObservationId =
                    records.firstAssociatedObservationId;
            Long savedSecondAssociatedObservationId =
                    records.secondAssociatedObservationId;

            Observation returnedUnassociatedObservation =
                    returnedUnassociated.stream()
                            .filter(observation ->
                                    observation.getId().equals(
                                            savedUnassociatedObservationId
                                    )
                            )
                            .findFirst()
                            .orElseThrow(() ->
                                    new AssertionError(
                                            "Unassociated observation was not returned."
                                    )
                            );
            assertEquals(
                    marker + "-unassociated",
                    returnedUnassociatedObservation.getDescription()
            );
            assertNotSame(
                    unassociatedObservation,
                    returnedUnassociatedObservation,
                    "RMI should return a serialized copy of the observation."
            );
            assertFalse(returnedUnassociated.stream().anyMatch(observation ->
                    observation.getId().equals(savedFirstAssociatedObservationId)
                            || observation.getId().equals(
                                    savedSecondAssociatedObservationId
                            )
            ));

            List<Incident> returnedIncidents =
                    incidentRemote.getAllIncidentsWithObservations();
            Long savedPopulatedIncidentId = records.populatedIncidentId;
            Long savedEmptyIncidentId = records.emptyIncidentId;
            List<Incident> testIncidents = returnedIncidents.stream()
                    .filter(incident ->
                            incident.getId().equals(savedPopulatedIncidentId)
                                    || incident.getId().equals(savedEmptyIncidentId)
                    )
                    .toList();
            assertEquals(2, testIncidents.size());

            Incident returnedPopulatedIncident = testIncidents.stream()
                    .filter(incident ->
                            incident.getId().equals(savedPopulatedIncidentId)
                    )
                    .findFirst()
                    .orElseThrow(() ->
                            new AssertionError("Populated incident was not returned.")
                    );
            assertEquals(
                    Set.of(
                            savedFirstAssociatedObservationId,
                            savedSecondAssociatedObservationId
                    ),
                    new HashSet<>(returnedPopulatedIncident.getObservations()
                            .stream()
                            .map(Observation::getId)
                            .toList())
            );
            assertTrue(returnedPopulatedIncident.getObservations().stream()
                    .allMatch(observation ->
                            observation.getDescription().startsWith(marker)
                    ));
            assertNotSame(
                    populatedIncident,
                    returnedPopulatedIncident,
                    "RMI should return a serialized copy of the incident."
            );
            assertNotSame(
                    firstAssociatedObservation,
                    returnedPopulatedIncident.getObservations().get(0),
                    "Nested observations should cross the RMI serialization boundary."
            );

            Incident returnedEmptyIncident = testIncidents.stream()
                    .filter(incident ->
                            incident.getId().equals(savedEmptyIncidentId)
                    )
                    .findFirst()
                    .orElseThrow(() ->
                            new AssertionError("Empty incident was not returned.")
                    );
            assertTrue(returnedEmptyIncident.getObservations().isEmpty());
        } finally {
            try {
                if (incidentRemoteObject != null) {
                    UnicastRemoteObject.unexportObject(
                            incidentRemoteObject,
                            true
                    );
                }
            } finally {
                try {
                    if (observationRemoteObject != null) {
                        UnicastRemoteObject.unexportObject(
                                observationRemoteObject,
                                true
                        );
                    }
                } finally {
                    cleanup(records);
                }
            }
        }
    }

    private Long findUserId(String username) throws SQLException {
        return userRepository.findAll().stream()
                .filter(user -> username.equals(user.getUsername()))
                .map(User::getId)
                .findFirst()
                .orElseThrow(() ->
                        new AssertionError("Expected demo user: " + username)
                );
    }

    private static void cleanup(TestRecords records) throws SQLException {
        if (records.unassociatedObservationId == null
                && records.firstAssociatedObservationId == null
                && records.secondAssociatedObservationId == null
                && records.populatedIncidentId == null
                && records.emptyIncidentId == null) {
            return;
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            assertValidationDatabase(connection);

            deleteObservation(connection, records.unassociatedObservationId);
            deleteObservation(connection, records.firstAssociatedObservationId);
            deleteObservation(connection, records.secondAssociatedObservationId);
            deleteIncident(connection, records.populatedIncidentId);
            deleteIncident(connection, records.emptyIncidentId);
        }
    }

    private static void deleteObservation(
            Connection connection,
            Long observationId
    ) throws SQLException {
        if (observationId != null) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM observations WHERE id = ?")) {
                statement.setLong(1, observationId);
                assertEquals(1, statement.executeUpdate());
            }
        }
    }

    private static void deleteIncident(
            Connection connection,
            Long incidentId
    ) throws SQLException {
        if (incidentId != null) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM incidents WHERE id = ?")) {
                statement.setLong(1, incidentId);
                assertEquals(1, statement.executeUpdate());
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
        private Long unassociatedObservationId;
        private Long firstAssociatedObservationId;
        private Long secondAssociatedObservationId;
        private Long populatedIncidentId;
        private Long emptyIncidentId;
    }
}
