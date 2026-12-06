package ecosignal.persistence;

import ecosignal.domain.Incident;
import ecosignal.domain.IncidentStatus;
import ecosignal.domain.Observation;
import ecosignal.domain.ObservationCategory;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

public class IncidentRepository {

    private final ObservationRepository observationRepository =
            new ObservationRepository();

    public Incident save(Incident incident) throws SQLException {

        String sql = """
                INSERT INTO incidents (category, status, created_at)
                VALUES (?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, incident.getCategory().name());
            statement.setString(2, incident.getStatus().name());
            statement.setTimestamp(3, Timestamp.from(incident.getCreatedAt()));

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    incident.setId(keys.getLong(1));
                    return incident;
                }
                throw new SQLException("Creating incident failed: no ID returned.");
            }
        }
    }

    public Optional<Incident> findById(Long id) throws SQLException {

        String sql = "SELECT * FROM incidents WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }

                Incident incident = mapIncident(rs);

                for (Observation observation :
                        observationRepository.findByIncidentId(id)) {
                    incident.addObservation(observation);
                }

                return Optional.of(incident);
            }
        }
    }

    public List<Incident> findAll() throws SQLException {

        String sql = "SELECT * FROM incidents ORDER BY created_at DESC";
        List<Incident> incidents = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                incidents.add(mapIncident(rs));
            }
        }

        return incidents;
    }

    public List<Incident> findAllWithObservations() throws SQLException {

        String sql = """
                SELECT
                    i.id AS incident_id,
                    i.category AS incident_category,
                    i.status AS incident_status,
                    i.created_at AS incident_created_at,
                    o.id AS observation_id,
                    o.user_id AS observation_user_id,
                    o.category AS observation_category,
                    o.latitude AS observation_latitude,
                    o.longitude AS observation_longitude,
                    o.description AS observation_description,
                    o.created_at AS observation_created_at
                FROM incidents i
                LEFT JOIN observations o ON o.incident_id = i.id
                ORDER BY i.created_at DESC, o.created_at ASC
                """;

        LinkedHashMap<Long, Incident> incidents = new LinkedHashMap<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                long incidentId = rs.getLong("incident_id");
                Incident incident = incidents.get(incidentId);

                if (incident == null) {
                    incident = mapJoinedIncident(rs);
                    incidents.put(incidentId, incident);
                }

                rs.getLong("observation_id");
                if (!rs.wasNull()) {
                    incident.addObservation(
                            observationRepository.mapObservation(
                                    rs,
                                    "observation_"
                            )
                    );
                }
            }
        }

        return new ArrayList<>(incidents.values());
    }

    public boolean updateStatus(Long incidentId, IncidentStatus status)
            throws SQLException {

        String sql = "UPDATE incidents SET status = ? WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, status.name());
            statement.setLong(2, incidentId);

            return statement.executeUpdate() > 0;
        }
    }

    public boolean associateObservation(Long incidentId, Long observationId)
            throws SQLException {

        String sql = """
                UPDATE observations
                SET incident_id = ?
                WHERE id = ? AND incident_id IS NULL
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, incidentId);
            statement.setLong(2, observationId);

            return statement.executeUpdate() > 0;
        }
    }

    private Incident mapIncident(ResultSet rs) throws SQLException {

        return new Incident(
                rs.getLong("id"),
                ObservationCategory.valueOf(rs.getString("category")),
                IncidentStatus.valueOf(rs.getString("status")),
                rs.getTimestamp("created_at").toInstant()
        );
    }

    private Incident mapJoinedIncident(ResultSet rs) throws SQLException {

        return new Incident(
                rs.getLong("incident_id"),
                ObservationCategory.valueOf(
                        rs.getString("incident_category")
                ),
                IncidentStatus.valueOf(rs.getString("incident_status")),
                rs.getTimestamp("incident_created_at").toInstant()
        );
    }
}