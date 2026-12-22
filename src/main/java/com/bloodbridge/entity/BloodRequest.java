package com.bloodbridge.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "blood_requests", schema = "public")
public class BloodRequest {

    @Id
    private UUID id;

    @Column(name = "requester_id", nullable = false)
    private UUID requesterId;

    @Column(name = "patient_name", nullable = false)
    private String patientName;

    @Column(name = "blood_group", nullable = false)
    private String bloodGroup;

    @Column(name = "hospital_name", nullable = false)
    private String hospitalName;

    @Column(name = "hospital_address", nullable = false)
    private String hospitalAddress;

    @Column(name = "city", nullable = false)
    private String city;

    private String locality;

    @Column(name = "units_required", nullable = false)
    private int unitsRequired;

    @Column(name = "contact_person", nullable = false)
    private String contactPerson;

    @Column(name = "contact_number", nullable = false)
    private String contactNumber;

    @Column(name = "urgency", nullable = false)
    private String urgency;

    @Column(name = "required_date", nullable = false)
    private LocalDate requiredDate;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "additional_details")
    private String additionalDetails;

    @Column(name = "share_additional_details", nullable = false)
    private boolean shareAdditionalDetails;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "radius_km", nullable = false)
    private int radiusKm = 10;

    @Column(name = "consent_given", nullable = false)
    private boolean consentGiven;

    @Column(name = "flagged", nullable = false)
    private boolean flagged;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private Instant updatedAt;

    protected BloodRequest() {
    }

    public BloodRequest(UUID id, UUID requesterId, String patientName, String bloodGroup,
                        String hospitalName, String hospitalAddress, String city, String locality,
                        int unitsRequired, String contactPerson, String contactNumber, String urgency,
                        LocalDate requiredDate, String status, String additionalDetails,
                        boolean consentGiven, boolean flagged) {
        this.id = id;
        this.requesterId = requesterId;
        this.patientName = patientName;
        this.bloodGroup = bloodGroup;
        this.hospitalName = hospitalName;
        this.hospitalAddress = hospitalAddress;
        this.city = city;
        this.locality = locality;
        this.unitsRequired = unitsRequired;
        this.contactPerson = contactPerson;
        this.contactNumber = contactNumber;
        this.urgency = urgency;
        this.requiredDate = requiredDate;
        this.status = status;
        this.additionalDetails = additionalDetails;
        this.consentGiven = consentGiven;
        this.flagged = flagged;
    }

    public UUID getId() { return id; }
    public UUID getRequesterId() { return requesterId; }
    public String getPatientName() { return patientName; }
    public String getBloodGroup() { return bloodGroup; }
    public String getHospitalName() { return hospitalName; }
    public String getHospitalAddress() { return hospitalAddress; }
    public String getCity() { return city; }
    public String getLocality() { return locality; }
    public int getUnitsRequired() { return unitsRequired; }
    public String getContactPerson() { return contactPerson; }
    public String getContactNumber() { return contactNumber; }
    public String getUrgency() { return urgency; }
    public LocalDate getRequiredDate() { return requiredDate; }
    public String getStatus() { return status; }
    public String getAdditionalDetails() { return additionalDetails; }
    public boolean isShareAdditionalDetails() { return shareAdditionalDetails; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public int getRadiusKm() { return radiusKm; }
    public boolean isConsentGiven() { return consentGiven; }
    public boolean isFlagged() { return flagged; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setPatientName(String patientName) { this.patientName = patientName; }
    public void setBloodGroup(String bloodGroup) { this.bloodGroup = bloodGroup; }
    public void setHospitalName(String hospitalName) { this.hospitalName = hospitalName; }
    public void setHospitalAddress(String hospitalAddress) { this.hospitalAddress = hospitalAddress; }
    public void setCity(String city) { this.city = city; }
    public void setLocality(String locality) { this.locality = locality; }
    public void setUnitsRequired(int unitsRequired) { this.unitsRequired = unitsRequired; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }
    public void setContactNumber(String contactNumber) { this.contactNumber = contactNumber; }
    public void setUrgency(String urgency) { this.urgency = urgency; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }
    public void setStatus(String status) { this.status = status; }
    public void setAdditionalDetails(String additionalDetails) { this.additionalDetails = additionalDetails; }
    public void setShareAdditionalDetails(boolean shareAdditionalDetails) { this.shareAdditionalDetails = shareAdditionalDetails; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public void setRadiusKm(int radiusKm) { this.radiusKm = radiusKm; }
    public void setConsentGiven(boolean consentGiven) { this.consentGiven = consentGiven; }
    public void setFlagged(boolean flagged) { this.flagged = flagged; }
}
