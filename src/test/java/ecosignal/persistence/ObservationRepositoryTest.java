package ecosignal.persistence;

import ecosignal.domain.Observation;
import ecosignal.domain.ObservationCategory;
import ecosignal.domain.Incident;
import ecosignal.domain.User;
import ecosignal.service.ObservationService;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ObservationRepositoryTest {

    private static final long DEMO_OBSERVER_ID = 1L;
    private static final String DEMO_OBSERVER_USERNAME = "demo.observer";
    private static final String DEMO_FIELD_AGENT_USERNAME = "demo.field-agent";

    private final ObservationRepository repository = new ObservationRepository();
    private final IncidentRepository incidentRepository =
            new IncidentRepository();
    private final UserRepository userRepository = new UserRepository();
    private final ObservationService observationService =
            new ObservationService();

    @Test
    void shouldSaveAndRetrieveObservationInValidationDatabase() throws Exception {
        String descriptionMarker = "jdbc-observation-test-" + UUID.randomUUID();
        Observation observation = null;
        Long observationId = null;
        boolean saveAttempted = false;

        try {
            try (Connection connection = DatabaseConnection.getConnection()) {
                assertValidationDatabase(connection);
            }

            observation = new Observation(
                    DEMO_OBSERVER_ID,
                    ObservationCategory.WASTE_ACCUMULATION,
                    12.3456,
                    45.6789,
                    descriptionMarker
            );

            saveAttempted = true;
            Observation saved = repository.save(observation);
            observationId = saved.getId();

            assertNotNull(observationId, "PostgreSQL should generate an observation ID.");
            assertEquals(observationId, observation.getId());

            Observation byId = repository.findById(observationId)
                    .orElseThrow(() -> new AssertionError("Saved observation was not found."));

            assertEquals(observationId, byId.getId());
            assertEquals(DEMO_OBSERVER_ID, byId.getUserId().longValue());
            assertEquals(ObservationCategory.WASTE_ACCUMULATION, byId.getCategory());
            assertEquals(12.3456, byId.getLatitude(), 0.000000001);
            assertEquals(45.6789, byId.getLongitude(), 0.000000001);
            assertEquals(descriptionMarker, byId.getDescription());
            assertTrue(
                    Duration.between(observation.getCreatedAt(), byId.getCreatedAt())
                            .abs()
                            .compareTo(Duration.ofNanos(1_000)) <= 0,
                    "TIMESTAMPTZ round-trip should be within PostgreSQL's microsecond precision."
            );

            long savedId = observationId;
            assertTrue(
                    repository.findByUserId(DEMO_OBSERVER_ID).stream()
                            .anyMatch(item -> item.getId().equals(savedId)),
                    "The saved observation should appear in the observer's results."
            );
        } finally {
            if (saveAttempted) {
                try (Connection connection = DatabaseConnection.getConnection()) {
                    assertValidationDatabase(connection);

                    if (observationId != null) {
                        try (PreparedStatement statement = connection.prepareStatement(
                                "DELETE FROM observations WHERE id = ?")) {
                            statement.setLong(1, observationId);
                            assertEquals(1, statement.executeUpdate());
                        }
                    }
                }
            }
        }
    }

    @Test
    void shouldReturnOnlyUnassociatedObservationsAcrossReporters()
            throws Exception {
        String marker = "unassociated-observation-test-" + UUID.randomUUID();
        Long unassociatedObservationId = null;
        Long associatedObservationId = null;
        Long incidentId = null;
        boolean writesStarted = false;

        try {
            try (Connection connection = DatabaseConnection.getConnection()) {
                assertValidationDatabase(connection);
            }

            Long observerId = findUserId(DEMO_OBSERVER_USERNAME);
            Long fieldAgentId = findUserId(DEMO_FIELD_AGENT_USERNAME);
            assertFalse(observerId.equals(fieldAgentId));

            Observation unassociated = new Observation(
                    observerId,
                    ObservationCategory.WASTE_ACCUMULATION,
                    12.3456,
                    45.6789,
                    marker + "-unassociated"
            );
            Observation associated = new Observation(
                    fieldAgentId,
                    ObservationCategory.WASTE_ACCUMULATION,
                    13.3456,
                    46.6789,
                    marker + "-associated"
            );

            writesStarted = true;
            unassociatedObservationId = repository.save(unassociated).getId();
            associatedObservationId = repository.save(associated).getId();
            incidentId = incidentRepository.save(
                    new Incident(ObservationCategory.WASTE_ACCUMULATION)
            ).getId();

            assertNotNull(unassociatedObservationId);
            assertNotNull(associatedObservationId);
            assertNotNull(incidentId);
            assertTrue(
                    incidentRepository.associateObservation(
                            incidentId,
                            associatedObservationId
                    )
            );

            Long savedUnassociatedObservationId = unassociatedObservationId;
            Long savedAssociatedObservationId = associatedObservationId;
            List<Observation> unassociatedObservations =
                    repository.findUnassociated();
            assertTrue(unassociatedObservations.stream().anyMatch(
                    item -> item.getId().equals(savedUnassociatedObservationId)
            ));
            assertFalse(unassociatedObservations.stream().anyMatch(
                    item -> item.getId().equals(savedAssociatedObservationId)
            ));

            List<Observation> serviceResults =
                    observationService.getUnassociatedObservations();
            assertTrue(serviceResults.stream().anyMatch(
                    item -> item.getId().equals(savedUnassociatedObservationId)
            ));
            assertFalse(serviceResults.stream().anyMatch(
                    item -> item.getId().equals(savedAssociatedObservationId)
            ));

            assertTrue(repository.findByUserId(observerId).stream().anyMatch(
                    item -> item.getId().equals(savedUnassociatedObservationId)
            ));
            assertTrue(repository.findByUserId(fieldAgentId).stream().anyMatch(
                    item -> item.getId().equals(savedAssociatedObservationId)
            ));
        } finally {
            if (writesStarted) {
                try (Connection connection = DatabaseConnection.getConnection()) {
                    assertValidationDatabase(connection);

                    deleteObservation(connection, unassociatedObservationId);
                    deleteObservation(connection, associatedObservationId);
                    deleteIncident(connection, incidentId);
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
