package ecosignal.domain;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

import static ecosignal.domain.EvidenceStatus.*;

public class Evidence implements Serializable {
    private Long id;
    private Long interventionId;
    private Long submittedByUserId;
    private String description;
    private String fileUrl;
    private EvidenceStatus status;
    private Instant submittedAt;
    private Long reviewedByUserId;
    private Instant reviewedAt;
    private String reviewComment;

    public Evidence(
            Long interventionId,
            Long submittedByUserId,
            String description,
            String fileUrl
    ) {
        Objects.requireNonNull(interventionId);
        Objects.requireNonNull(submittedByUserId);
        Objects.requireNonNull(description);
        Objects.requireNonNull(fileUrl);
        if (description.isBlank()) {
            throw new IllegalArgumentException("description should not be blank");
        }
        if (fileUrl.isBlank()) {
            throw new IllegalArgumentException("file url should not be blank");
        }
        this.description = description;
        this.fileUrl = fileUrl;
        this.interventionId = interventionId;
        this.submittedByUserId = submittedByUserId;
        this.status = PENDING;
        this.submittedAt = Instant.now();
    }

    public Evidence(
            Long id,
            Long interventionId,
            Long submittedByUserId,
            String description,
            String fileUrl,
            EvidenceStatus status,
            Instant submittedAt,
            Long reviewedByUserId,
            Instant reviewedAt,
            String reviewComment
    ) {
        this(interventionId, submittedByUserId, description, fileUrl);
        this.id = id;
        this.status = Objects.requireNonNull(status);
        this.submittedAt = Objects.requireNonNull(submittedAt);
        this.reviewedByUserId = reviewedByUserId;
        this.reviewedAt = reviewedAt;
        this.reviewComment = reviewComment;
    }

    public void approve(Long reviewedByUserId) {
        Objects.requireNonNull(reviewedByUserId);
        if (!this.status.canTransitionTo(APPROVED)) {
            throw new IllegalStateException("evidence cannot be approved");
        }
        this.status = APPROVED;
        this.reviewedByUserId = reviewedByUserId;
        this.reviewedAt = Instant.now();
    }

    public void reject(Long reviewedByUserId, String reviewComment) {
        Objects.requireNonNull(reviewComment);
        Objects.requireNonNull(reviewedByUserId);
        if (reviewComment.isBlank()) {
            throw new IllegalArgumentException("review comment cannot be blank");
        }
        if (!this.status.canTransitionTo(REJECTED)) {
            throw new IllegalStateException("evidence cannot be rejected");
        }
        this.reviewedByUserId = reviewedByUserId;
        this.reviewComment = reviewComment;
        this.status = REJECTED;
        this.reviewedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public EvidenceStatus getStatus() {
        return status;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public Long getInterventionId() {
        return interventionId;
    }

    public Long getReviewedByUserId() {
        return reviewedByUserId;
    }

    public Long getSubmittedByUserId() {
        return submittedByUserId;
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public String getReviewComment() {
        return reviewComment;
    }

    public void setId(Long id) {
        this.id = id;
    }
}
