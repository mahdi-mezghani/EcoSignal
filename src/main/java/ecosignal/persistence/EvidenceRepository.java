package ecosignal.persistence;

import ecosignal.domain.Evidence;
import ecosignal.domain.EvidenceStatus;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EvidenceRepository {

    public Evidence save(Evidence evidence) throws SQLException {

        String sql = """
                INSERT INTO evidence
                (intervention_id, submitted_by_user_id, description,
                 file_url, status, submitted_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setLong(1, evidence.getInterventionId());
            statement.setLong(2, evidence.getSubmittedByUserId());
            statement.setString(3, evidence.getDescription());
            statement.setString(4, evidence.getFileUrl());
            statement.setString(5, evidence.getStatus().name());
            statement.setTimestamp(6, Timestamp.from(evidence.getSubmittedAt()));

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    evidence.setId(keys.getLong(1));
                    return evidence;
                }
                throw new SQLException("Creating evidence failed: no ID returned.");
            }
        }
    }

    public Optional<Evidence> findById(Long id) throws SQLException {

        String sql = "SELECT * FROM evidence WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapEvidence(rs));
                }
                return Optional.empty();
            }
        }
    }

    public List<Evidence> findByInterventionId(Long interventionId)
            throws SQLException {

        String sql = """
                SELECT * FROM evidence
                WHERE intervention_id = ?
                ORDER BY submitted_at DESC
                """;

        List<Evidence> evidenceList = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, interventionId);

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    evidenceList.add(mapEvidence(rs));
                }
            }
        }

        return evidenceList;
    }

    public boolean updateReview(Evidence evidence) throws SQLException {

        try (Connection connection = DatabaseConnection.getConnection()) {
            return updateReview(evidence, connection);
        }
    }

    public boolean updateReview(Evidence evidence, Connection connection)
            throws SQLException {

        String sql = """
                UPDATE evidence
                SET status = ?, reviewed_by_user_id = ?,
                    reviewed_at = ?, review_comment = ?
                WHERE id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, evidence.getStatus().name());

            if (evidence.getReviewedByUserId() == null) {
                statement.setNull(2, Types.BIGINT);
            } else {
                statement.setLong(2, evidence.getReviewedByUserId());
            }

            if (evidence.getReviewedAt() == null) {
                statement.setNull(3, Types.TIMESTAMP_WITH_TIMEZONE);
            } else {
                statement.setTimestamp(3, Timestamp.from(evidence.getReviewedAt()));
            }

            statement.setString(4, evidence.getReviewComment());
            statement.setLong(5, evidence.getId());

            return statement.executeUpdate() > 0;
        }
    }

    private Evidence mapEvidence(ResultSet rs) throws SQLException {

        long reviewerId = rs.getLong("reviewed_by_user_id");
        Long reviewedBy = rs.wasNull() ? null : reviewerId;

        Timestamp reviewedTimestamp = rs.getTimestamp("reviewed_at");

        return new Evidence(
                rs.getLong("id"),
                rs.getLong("intervention_id"),
                rs.getLong("submitted_by_user_id"),
                rs.getString("description"),
                rs.getString("file_url"),
                EvidenceStatus.valueOf(rs.getString("status")),
                rs.getTimestamp("submitted_at").toInstant(),
                reviewedBy,
                reviewedTimestamp == null ? null : reviewedTimestamp.toInstant(),
                rs.getString("review_comment")
        );
    }
}