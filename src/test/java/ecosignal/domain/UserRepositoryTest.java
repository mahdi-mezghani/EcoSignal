package ecosignal.persistence;

import ecosignal.domain.User;
import ecosignal.domain.UserRole;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UserRepositoryTest {

    private final UserRepository repository = new UserRepository();

    @Test
    void shouldSaveAndRetrieveUser() throws Exception {

        User user = new User(
                "integration_test_user",
                "integration@test.com",
                "test_password_hash",
                "Integration Test",
                UserRole.OBSERVER
        );

        repository.save(user);

        assertNotNull(user.getId());

        User retrieved = repository.findById(user.getId())
                .orElseThrow();

        assertEquals(user.getId(), retrieved.getId());
        assertEquals(user.getUsername(), retrieved.getUsername());
        assertEquals(user.getEmail(), retrieved.getEmail());
        assertEquals(user.getFullName(), retrieved.getFullName());
        assertEquals(user.getRole(), retrieved.getRole());
        assertEquals(user.isActive(), retrieved.isActive());

        repository.deleteById(user.getId());
    }
}