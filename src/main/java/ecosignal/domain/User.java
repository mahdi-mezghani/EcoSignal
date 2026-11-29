package ecosignal.domain;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

public class User implements Serializable {
    private Long id;
    private String username;
    private String email;
    private String passwordHash;
    private String fullName;
    private UserRole role;
    private boolean active;
    private Instant createdAt;

    public User(
            String username,
            String email,
            String passwordHash,
            String fullName,
            UserRole role
    ) {
        Objects.requireNonNull(username);
        Objects.requireNonNull(email);
        Objects.requireNonNull(passwordHash);
        Objects.requireNonNull(fullName);
        Objects.requireNonNull(role);
        if (username.isBlank()) {
            throw new IllegalArgumentException("username must not be blank");
        }
        if (email.isBlank()) {
            throw new IllegalArgumentException("email must not be blank");
        }
        if (passwordHash.isBlank()) {
            throw new IllegalArgumentException("password hash must not be blank");
        }
        if (fullName.isBlank()) {
            throw new IllegalArgumentException("full name must not be blank");
        }
        this.active = true;
        this.fullName = fullName;
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.createdAt = Instant.now();
    }
    public User(String username,
                String email,
                String passwordHash,
                String fullName,
                UserRole role,
                Instant createdAt,
                boolean active){
        Objects.requireNonNull(createdAt);
        this(username, email, passwordHash, fullName, role);
        this.active=active;
        this.createdAt=createdAt;
    }

    public void deactivate(){
        active = false;
    }
    public void activate(){
        active = true;
    }

    public Long getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getUsername() {
        return username;
    }

    public UserRole getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public void setId(Long id) {
        this.id = id;
    }
}
