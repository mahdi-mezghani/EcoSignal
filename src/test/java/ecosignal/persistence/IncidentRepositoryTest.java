package ecosignal.persistence;

import ecosignal.domain.Incident;
import ecosignal.domain.IncidentStatus;
import ecosignal.domain.Observation;
import ecosignal.domain.ObservationCategory;
import ecosignal.service.IncidentService;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IncidentRepositoryTest {

    private static final long DEMO_OBSERVER_ID = 1L;
    private static final ObservationCategory CATEGORY =
            ObservationCategory.WASTE_ACCUMULATION;

    private final IncidentRepository incidentRepository =
            new IncidentRepository();
    private final IncidentService incidentService = new IncidentService();
    private final ObservationRepository observationRepository =
            new ObservationRepository();

    @Test
    void shouldPersistIncidentAndAssociateObservation() throws Exception {
        String description = "incident-repository-test-" + UUID.randomUUID();
        Observation observation = new Observation(
                DEMO_OBSERVER_ID,
                CATEGORY,
                40.7128,
                -74.0060,
                description
        );
        Long observationId = null;
        Long incidentId = null;

        try {
            try (Connection connection = DatabaseConnection.getConnection()) {
                assertValidationDatabase(connection);
            }

            Observation savedObservation = observationRepository.save(observation);
            observationId = savedObservation.getId();
            assertNotNull(observationId, "Observation should receive a generated ID.");

            Incident incident = new Incident(CATEGORY);
            Incident savedIncident = incidentService.createIncident(incident);
            incidentId = savedIncident.getId();
            assertNotNull(incidentId, "Incident should receive a generated ID.");

            incidentService.associateObservation(incidentId, observationId);

            Incident retrieved = incidentRepository.findById(incidentId)
                    .orElseThrow(() -> new AssertionError("Saved incident was not found."));

            assertEquals(incidentId, retrieved.getId());
            assertEquals(CATEGORY, retrieved.getCategory());
            assertEquals(IncidentStatus.REPORTED, retrieved.getStatus());

            long savedObservationId = observationId;
            Observation associatedObservation = retrieved.getObservations().stream()
                    .filter(item -> item.getId().equals(savedObservationId))
                    .findFirst()
                    .orElseThrow(() ->
                            new AssertionError("Test observation was not associated.")
                    );

            assertEquals(savedObservationId, associatedObservation.getId().longValue());
            assertEquals(CATEGORY, associatedObservation.getCategory());
        } finally {
            if (observationId != null || incidentId != null) {
                try (Connection connection = DatabaseConnection.getConnection()) {
                    assertValidationDatabase(connection);

                    int observationsDeleted = 0;
                    if (observationId != null) {
                        try (PreparedStatement statement = connection.prepareStatement(
                                "DELETE FROM observations WHERE id = ?")) {
                            statement.setLong(1, observationId);
                            observationsDeleted = statement.executeUpdate();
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

                    if (observationId != null) {
                        assertEquals(1, observationsDeleted);
                    }
                    if (incidentId != null) {
                        assertEquals(1, incidentsDeleted);
                    }
                }
            }
        }
    }

    @Test
    void shouldReturnIncidentsWithObservationsAndIncludeEmptyIncidents()
            throws Exception {
        String marker = "incident-with-observations-test-" + UUID.randomUUID();
        Long firstObservationId = null;
        Long secondObservationId = null;
        Long populatedIncidentId = null;
        Long emptyIncidentId = null;

        try {
            try (Connection connection = DatabaseConnection.getConnection()) {
                assertValidationDatabase(connection);
            }

            firstObservationId = observationRepository.save(
                    new Observation(
                            DEMO_OBSERVER_ID,
                            CATEGORY,
                            41.7128,
                            -75.0060,
                            marker + "-first"
                    )
            ).getId();
            secondObservationId = observationRepository.save(
                    new Observation(
                            DEMO_OBSERVER_ID,
                            CATEGORY,
                            42.7128,
                            -76.0060,
                            marker + "-second"
                    )
            ).getId();
            populatedIncidentId = incidentRepository.save(
                    new Incident(CATEGORY)
            ).getId();
            emptyIncidentId = incidentRepository.save(
                    new Incident(ObservationCategory.WATER_LEAKAGE)
            ).getId();

            assertNotNull(firstObservationId);
            assertNotNull(secondObservationId);
            assertNotNull(populatedIncidentId);
            assertNotNull(emptyIncidentId);

            incidentService.associateObservation(
                    populatedIncidentId,
                    firstObservationId
            );
            incidentService.associateObservation(
                    populatedIncidentId,
                    secondObservationId
            );

            Long savedFirstObservationId = firstObservationId;
            Long savedSecondObservationId = secondObservationId;
            Long savedPopulatedIncidentId = populatedIncidentId;
            Long savedEmptyIncidentId = emptyIncidentId;
            List<Incident> testIncidents =
                    incidentService.getAllIncidentsWithObservations().stream()
                            .filter(incident ->
                                    incident.getId().equals(savedPopulatedIncidentId)
                                            || incident.getId().equals(savedEmptyIncidentId)
                            )
                            .toList();
            assertEquals(2, testIncidents.size());

            Incident populatedIncident = testIncidents.stream()
                    .filter(incident ->
                            incident.getId().equals(savedPopulatedIncidentId)
                    )
                    .findFirst()
                    .orElseThrow(() ->
                            new AssertionError("Populated incident was not returned.")
                    );
            assertEquals(
                    Set.of(savedFirstObservationId, savedSecondObservationId),
                    new HashSet<>(populatedIncident.getObservations().stream()
                            .map(Observation::getId)
                            .toList())
            );

            Incident emptyIncident = testIncidents.stream()
                    .filter(incident ->
                            incident.getId().equals(savedEmptyIncidentId)
                    )
                    .findFirst()
                    .orElseThrow(() ->
                            new AssertionError("Empty incident was not returned.")
                    );
            assertTrue(emptyIncident.getObservations().isEmpty());
        } finally {
            if (firstObservationId != null
                    || secondObservationId != null
                    || populatedIncidentId != null
                    || emptyIncidentId != null) {
                try (Connection connection = DatabaseConnection.getConnection()) {
                    assertValidationDatabase(connection);

                    deleteObservation(connection, firstObservationId);
                    deleteObservation(connection, secondObservationId);
                    deleteIncident(connection, populatedIncidentId);
                    deleteIncident(connection, emptyIncidentId);
                }
            }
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
}
