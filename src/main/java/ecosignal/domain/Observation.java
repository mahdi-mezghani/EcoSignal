package ecosignal.domain;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

public class Observation implements Serializable {

    private Long id;
    private Long userId;
    private ObservationCategory category;
    private double latitude;
    private double longitude;
    private String description;
    private Instant createdAt;

    public Observation(
            Long userId,
            ObservationCategory category,
            double latitude,
            double longitude,
            String description
    ) {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude) ||
                latitude < -90 || latitude > 90 ||
                longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("latitude should be between -90 and 90 and longitude should be between -180 and 180");
        }

        Objects.requireNonNull(userId);
        Objects.requireNonNull(category);
        if (description == null || description.isBlank()){
            throw new IllegalArgumentException("description must not be blank");
        }

        this.userId = userId;
        this.category = category;
        this.latitude = latitude;
        this.longitude = longitude;
        this.description = description;
        this.createdAt = Instant.now();
    }

    public Observation(
            Long userId,
            ObservationCategory category,
            double latitude,
            double longitude,
            String description,
            Instant createdAt
    ) {
        this(userId, category, latitude, longitude, description);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public Long getId() {
        return id;
    }

    public ObservationCategory getCategory() {
        return category;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public Long getUserId() {
        return userId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getDescription() {
        return description;
    }
}
