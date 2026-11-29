package ecosignal.domain;

import java.time.Instant;
import java.util.Objects;

public class Organization {
    private Long id;
    private String name;
    private String description;
    private String contactEmail;
    private boolean active;
    private Instant createdAt;
    public Organization(String name, String description, String contactEmail) {
        Objects.requireNonNull(name);
        Objects.requireNonNull(description);
        Objects.requireNonNull(contactEmail);

        if (name.isBlank()) {
            throw new IllegalArgumentException("organization name must not be blank");
        }
        if (description.isBlank()) {
            throw new IllegalArgumentException("organization description must not be blank");
        }
        if (contactEmail.isBlank()) {
            throw new IllegalArgumentException("contact email must not be blank");
        }

        this.name = name;
        this.description = description;
        this.contactEmail = contactEmail;
        this.active = true;
        this.createdAt = Instant.now();
    }

    public Organization(
            String name,
            String description,
            String contactEmail,
            boolean active,
            Instant createdAt
    ) {
        this(name, description, contactEmail);
        this.active = active;
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public void activate() {
        active = true;
    }

    public void deactivate() {
        active = false;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setId(Long id) {
        this.id = id;
    }
}
