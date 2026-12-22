package com.bloodbridge.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "donor_connections", schema = "public")
public class DonorConnection {

    @Id
    private UUID id;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Column(name = "donor_id", nullable = false)
    private UUID donorId;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "initiated_by", nullable = false)
    private String initiatedBy;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "thank_you_note", length = 300)
    private String thankYouNote;

    protected DonorConnection() {
    }

    public DonorConnection(UUID id, UUID requestId, UUID donorId, String status) {
        this(id, requestId, donorId, status, "requester");
    }

    public DonorConnection(UUID id, UUID requestId, UUID donorId, String status, String initiatedBy) {
        this.id = id;
        this.requestId = requestId;
        this.donorId = donorId;
        this.status = status;
        this.initiatedBy = initiatedBy;
    }

    public UUID getId() { return id; }
    public UUID getRequestId() { return requestId; }
    public UUID getDonorId() { return donorId; }
    public String getStatus() { return status; }
    public String getInitiatedBy() { return initiatedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCompletedAt() { return completedAt; }
    public String getThankYouNote() { return thankYouNote; }
    public void setStatus(String status) { this.status = status; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    public void setThankYouNote(String thankYouNote) { this.thankYouNote = thankYouNote; }
}
