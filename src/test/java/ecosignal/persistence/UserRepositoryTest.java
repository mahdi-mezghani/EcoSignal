package ecosignal.persistence;

import ecosignal.domain.User;
import ecosignal.domain.UserRole;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserRepositoryTest {

    private final UserRepository repository = new UserRepository();

    @Test
    void shouldSaveAndRetrieveUser() throws Exception {
        String uniqueSuffix = UUID.randomUUID().toString();

        User user = new User(
                "integration_test_" + uniqueSuffix,
                "integration_test_" + uniqueSuffix + "@example.invalid",
                "test_password_hash",
                "Integration Test",
                UserRole.OBSERVER
        );
        Long generatedId = null;

        try {
            try (Connection connection = DatabaseConnection.getConnection()) {
                assertValidationDatabase(connection);
            }

            User saved = repository.save(user);
            generatedId = saved.getId();

            assertNotNull(generatedId);

            User retrieved = repository.findById(generatedId)
                    .orElseThrow();

            assertEquals(generatedId, retrieved.getId());
            assertEquals(user.getUsername(), retrieved.getUsername());
            assertEquals(user.getEmail(), retrieved.getEmail());
            assertEquals(user.getFullName(), retrieved.getFullName());
            assertEquals(user.getRole(), retrieved.getRole());
            assertEquals(user.isActive(), retrieved.isActive());
        } finally {
            if (generatedId != null) {
                try (Connection connection = DatabaseConnection.getConnection()) {
                    assertValidationDatabase(connection);

                    try (PreparedStatement statement = connection.prepareStatement(
                            "DELETE FROM users WHERE id = ?")) {
                        statement.setLong(1, generatedId);
                        assertEquals(1, statement.executeUpdate());
                    }
                }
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