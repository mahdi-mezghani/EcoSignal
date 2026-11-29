
package ecosignal.persistence;

import ecosignal.domain.Organization;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OrganizationRepository {

    private Organization mapOrganization(ResultSet rs) throws SQLException {
        Organization organization = new Organization(
                rs.getString("name"),
                rs.getString("description"),
                rs.getString("contact_email"),
                rs.getBoolean("active"),
                rs.getTimestamp("created_at").toInstant()
        );

        organization.setId(rs.getLong("id"));
        return organization;
    }

    public Organization save(Organization organization) throws SQLException {
        String sql = """
                INSERT INTO organizations
                (name, description, contact_email, active, created_at)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, organization.getName());
            statement.setString(2, organization.getDescription());
            statement.setString(3, organization.getContactEmail());
            statement.setBoolean(4, organization.isActive());
            statement.setTimestamp(5, Timestamp.from(organization.getCreatedAt()));

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    organization.setId(keys.getLong(1));
                    return organization;
                }
                throw new SQLException("Creating organization failed: no generated ID.");
            }
        }
    }

    public Optional<Organization> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM organizations WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapOrganization(rs));
                }
                return Optional.empty();
            }
        }
    }

    public List<Organization> findAll() throws SQLException {
        String sql = "SELECT * FROM organizations";
        List<Organization> organizations = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                organizations.add(mapOrganization(rs));
            }
        }

        return organizations;
    }

    public boolean update(Organization organization) throws SQLException {
        String sql = """
                UPDATE organizations
                SET name = ?, description = ?, contact_email = ?, active = ?
                WHERE id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, organization.getName());
            statement.setString(2, organization.getDescription());
            statement.setString(3, organization.getContactEmail());
            statement.setBoolean(4, organization.isActive());
            statement.setLong(5, organization.getId());

            return statement.executeUpdate() > 0;
        }
    }

    public boolean deleteById(Long id) throws SQLException {
        String sql = "DELETE FROM organizations WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        }
    }
}
