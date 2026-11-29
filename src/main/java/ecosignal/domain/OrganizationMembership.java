package ecosignal.domain;

import java.time.Instant;
import java.util.Objects;

public class OrganizationMembership {
    private Long id;
    private Long userId;
    private Long organizationId;
    private OrganizationRole role;
    private boolean active;
    private Instant joinedAt;

    public OrganizationMembership(Long userId, Long organizationId, OrganizationRole role) {
        Objects.requireNonNull(userId);
        Objects.requireNonNull(organizationId);
        Objects.requireNonNull(role);

        this.userId = userId;
        this.organizationId = organizationId;
        this.role = role;
        this.active = true;
        this.joinedAt = Instant.now();
    }
    public OrganizationMembership(
            Long userId,
            Long organizationId,
            OrganizationRole role,
            boolean active,
            Instant joinedAt
    ) {
        this(userId, organizationId, role);
        this.active = active;
        this.joinedAt = Objects.requireNonNull(joinedAt);
    }

    public void activate() {
        active = true;
    }

    public void deactivate() {
        active = false;
    }

    public void changeRole(OrganizationRole newRole) {
        Objects.requireNonNull(newRole);
        this.role = newRole;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getOrganizationId() {
        return organizationId;
    }

    public OrganizationRole getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public void setId(Long id) {
        this.id = id;
    }
}
