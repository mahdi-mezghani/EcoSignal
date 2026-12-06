package ecosignal.persistence;

import ecosignal.domain.Intervention;
import ecosignal.domain.InterventionStatus;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class InterventionRepository {

    public Intervention save(Intervention intervention) throws SQLException {

        String sql = """
                INSERT INTO interventions
                (incident_id, organization_id, assigned_agent_id,
                 description, status, created_at, started_at, completed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setLong(1, intervention.getIncidentId());
            statement.setLong(2, intervention.getOrganizationId());

            if (intervention.getAssignedAgentId() == null) {
                statement.setNull(3, Types.BIGINT);
            } else {
                statement.setLong(3, intervention.getAssignedAgentId());
            }

            statement.setString(4, intervention.getDescription());
            statement.setString(5, intervention.getStatus().name());
            statement.setTimestamp(6, Timestamp.from(intervention.getCreatedAt()));

            setNullableTimestamp(statement, 7, intervention.getStartedAt());
            setNullableTimestamp(statement, 8, intervention.getCompletedAt());

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    intervention.setId(keys.getLong(1));
                    return intervention;
                }
                throw new SQLException("Creating intervention failed: no ID returned.");
            }
        }
    }

    public Optional<Intervention> findById(Long id) throws SQLException {

        String sql = "SELECT * FROM interventions WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapIntervention(rs));
                }
                return Optional.empty();
            }
        }
    }

    public List<Intervention> findByIncidentId(Long incidentId)
            throws SQLException {

        return findByColumn("incident_id", incidentId);
    }

    public List<Intervention> findByOrganizationId(Long organizationId)
            throws SQLException {

        return findByColumn("organization_id", organizationId);
    }

    public List<Intervention> findAll() throws SQLException {

        String sql = "SELECT * FROM interventions ORDER BY created_at DESC";
        List<Intervention> interventions = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                interventions.add(mapIntervention(rs));
            }
        }

        return interventions;
    }

    private List<Intervention> findByColumn(String column, Long value)
            throws SQLException {

        // Column names are internal constants, never user input.
        String sql = "SELECT * FROM interventions WHERE " + column
                + " = ? ORDER BY created_at DESC";

        List<Intervention> interventions = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, value);

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    interventions.add(mapIntervention(rs));
                }
            }
        }

        return interventions;
    }

    public boolean update(Intervention intervention) throws SQLException {

        try (Connection connection = DatabaseConnection.getConnection()) {
            return update(intervention, connection);
        }
    }

    public boolean update(Intervention intervention, Connection connection)
            throws SQLException {

        String sql = """
                UPDATE interventions
                SET assigned_agent_id = ?, description = ?, status = ?,
                    started_at = ?, completed_at = ?
                WHERE id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            if (intervention.getAssignedAgentId() == null) {
                statement.setNull(1, Types.BIGINT);
            } else {
                statement.setLong(1, intervention.getAssignedAgentId());
            }

            statement.setString(2, intervention.getDescription());
            statement.setString(3, intervention.getStatus().name());

            setNullableTimestamp(statement, 4, intervention.getStartedAt());
            setNullableTimestamp(statement, 5, intervention.getCompletedAt());

            statement.setLong(6, intervention.getId());

            return statement.executeUpdate() > 0;
        }
    }

    private Intervention mapIntervention(ResultSet rs) throws SQLException {

        Intervention intervention = new Intervention(
                rs.getLong("incident_id"),
                rs.getLong("organization_id"),
                getNullableLong(rs, "assigned_agent_id"),
                rs.getString("description")
        );

        intervention.setId(rs.getLong("id"));

        // Restore persisted state.
        // This assumes you have a reconstruction constructor; see below.
        return new Intervention(
                rs.getLong("id"),
                rs.getLong("incident_id"),
                rs.getLong("organization_id"),
                getNullableLong(rs, "assigned_agent_id"),
                rs.getString("description"),
                InterventionStatus.valueOf(rs.getString("status")),
                rs.getTimestamp("created_at").toInstant(),
                toInstant(rs.getTimestamp("started_at")),
                toInstant(rs.getTimestamp("completed_at"))
        );
    }

    private Long getNullableLong(ResultSet rs, String column)
            throws SQLException {

        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    private java.time.Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private void setNullableTimestamp(
            PreparedStatement statement, int index, java.time.Instant instant)
            throws SQLException {

        if (instant == null) {
            statement.setNull(index, Types.TIMESTAMP_WITH_TIMEZONE);
        } else {
            statement.setTimestamp(index, Timestamp.from(instant));
        }
    }
}