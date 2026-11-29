package ecosignal.persistence;

import ecosignal.domain.OrganizationMembership;
import ecosignal.domain.OrganizationRole;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OrganizationMembershipRepository {

    public OrganizationMembership save(OrganizationMembership membership)
            throws SQLException {

        String sql = """
                INSERT INTO organization_memberships
                (user_id, organization_id, role, active, joined_at)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setLong(1, membership.getUserId());
            statement.setLong(2, membership.getOrganizationId());
            statement.setString(3, membership.getRole().name());
            statement.setBoolean(4, membership.isActive());
            statement.setTimestamp(5, Timestamp.from(membership.getJoinedAt()));

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    membership.setId(keys.getLong(1));
                    return membership;
                }
                throw new SQLException("Creating membership failed: no ID returned.");
            }
        }
    }

    public List<OrganizationMembership> findByUserId(Long userId)
            throws SQLException {

        String sql = """
                SELECT * FROM organization_memberships
                WHERE user_id = ?
                """;

        List<OrganizationMembership> memberships = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    memberships.add(mapMembership(rs));
                }
            }
        }

        return memberships;
    }

    public List<OrganizationMembership> findByOrganizationId(Long organizationId)
            throws SQLException {

        String sql = """
                SELECT * FROM organization_memberships
                WHERE organization_id = ?
                """;

        List<OrganizationMembership> memberships = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, organizationId);

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    memberships.add(mapMembership(rs));
                }
            }
        }

        return memberships;
    }

    public boolean update(OrganizationMembership membership)
            throws SQLException {

        String sql = """
                UPDATE organization_memberships
                SET role = ?, active = ?
                WHERE id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, membership.getRole().name());
            statement.setBoolean(2, membership.isActive());
            statement.setLong(3, membership.getId());

            return statement.executeUpdate() > 0;
        }
    }

    private OrganizationMembership mapMembership(ResultSet rs)
            throws SQLException {

        OrganizationMembership membership = new OrganizationMembership(
                rs.getLong("user_id"),
                rs.getLong("organization_id"),
                OrganizationRole.valueOf(rs.getString("role")),
                rs.getBoolean("active"),
                rs.getTimestamp("joined_at").toInstant()
        );

        membership.setId(rs.getLong("id"));
        return membership;
    }
}