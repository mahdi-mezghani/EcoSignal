package ecosignal.persistence;

import ecosignal.domain.Observation;
import ecosignal.domain.ObservationCategory;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ObservationRepository {

    public Observation save(Observation observation) throws SQLException {

        String sql = """
                INSERT INTO observations
                (user_id, category, latitude, longitude, description, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setLong(1, observation.getUserId());
            statement.setString(2, observation.getCategory().name());
            statement.setDouble(3, observation.getLatitude());
            statement.setDouble(4, observation.getLongitude());
            statement.setString(5, observation.getDescription());
            statement.setTimestamp(6, Timestamp.from(observation.getCreatedAt()));

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    observation.setId(keys.getLong(1));
                    return observation;
                }
                throw new SQLException("Creating observation failed: no ID returned.");
            }
        }
    }

    public Optional<Observation> findById(Long id) throws SQLException {

        String sql = "SELECT * FROM observations WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapObservation(rs));
                }
                return Optional.empty();
            }
        }
    }

    public List<Observation> findUnassociated() throws SQLException {

        String sql = """
                SELECT * FROM observations
                WHERE incident_id IS NULL
                ORDER BY created_at DESC
                """;

        List<Observation> observations = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                observations.add(mapObservation(rs));
            }
        }

        return observations;
    }

    public List<Observation> findByUserId(Long userId) throws SQLException {

        String sql = """
                SELECT * FROM observations
                WHERE user_id = ?
                ORDER BY created_at DESC
                """;

        List<Observation> observations = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    observations.add(mapObservation(rs));
                }
            }
        }

        return observations;
    }

    public List<Observation> findByIncidentId(Long incidentId) throws SQLException {

        String sql = """
                SELECT * FROM observations
                WHERE incident_id = ?
                ORDER BY created_at
                """;

        List<Observation> observations = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, incidentId);

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    observations.add(mapObservation(rs));
                }
            }
        }

        return observations;
    }

    private Observation mapObservation(ResultSet rs) throws SQLException {
        return mapObservation(rs, "");
    }

    Observation mapObservation(ResultSet rs, String columnPrefix)
            throws SQLException {

        Observation observation = new Observation(
                rs.getLong(columnPrefix + "user_id"),
                ObservationCategory.valueOf(
                        rs.getString(columnPrefix + "category")
                ),
                rs.getDouble(columnPrefix + "latitude"),
                rs.getDouble(columnPrefix + "longitude"),
                rs.getString(columnPrefix + "description"),
                rs.getTimestamp(columnPrefix + "created_at").toInstant()
        );

        observation.setId(rs.getLong(columnPrefix + "id"));
        return observation;
    }
}