package com.bloodbridge.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "donors", schema = "public")
public class Donor {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "blood_group", nullable = false)
    private String bloodGroup;

    @Column(name = "age", nullable = false)
    private int age;

    @Column(name = "gender", nullable = false)
    private String gender;

    @Column(name = "last_donation_date")
    private LocalDate lastDonationDate;

    @Column(name = "availability", nullable = false)
    private boolean availability;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "contact_consent", nullable = false)
    private boolean contactConsent;

    @Column(name = "profile_details_consent", nullable = false)
    private boolean profileDetailsConsent;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Transient
    private String matchDisplayName;

    @Transient
    private String matchCity;

    @Transient
    private String matchLocality;

    @Transient
    private String matchPhone;

    protected Donor() {
    }

    public Donor(UUID id, UUID userId, String bloodGroup, int age, String gender, LocalDate lastDonationDate,
                 boolean availability, boolean active, boolean contactConsent) {
        this.id = id;
        this.userId = userId;
        this.bloodGroup = bloodGroup;
        this.age = age;
        this.gender = gender;
        this.lastDonationDate = lastDonationDate;
        this.availability = availability;
        this.active = active;
        this.contactConsent = contactConsent;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getBloodGroup() { return bloodGroup; }
    public int getAge() { return age; }
    public String getGender() { return gender; }
    public LocalDate getLastDonationDate() { return lastDonationDate; }
    public boolean isAvailable() { return availability; }
    public boolean isActive() { return active; }
    public boolean hasContactConsent() { return contactConsent; }
    public boolean hasProfileDetailsConsent() { return profileDetailsConsent; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public Instant getCreatedAt() { return createdAt; }
    public String getMatchDisplayName() { return matchDisplayName; }
    public String getMatchCity() { return matchCity; }
    public String getMatchLocality() { return matchLocality; }
    public String getMatchPhone() { return matchPhone; }

    public void setBloodGroup(String bloodGroup) { this.bloodGroup = bloodGroup; }
    public void setAge(int age) { this.age = age; }
    public void setGender(String gender) { this.gender = gender; }
    public void setLastDonationDate(LocalDate lastDonationDate) { this.lastDonationDate = lastDonationDate; }
    public void setAvailable(boolean available) { this.availability = available; }
    public void setActive(boolean active) { this.active = active; }
    public void setContactConsent(boolean contactConsent) { this.contactConsent = contactConsent; }
    public void setProfileDetailsConsent(boolean profileDetailsConsent) { this.profileDetailsConsent = profileDetailsConsent; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public void setMatchData(String displayName, String city, String locality, String phone) {
        this.matchDisplayName = displayName;
        this.matchCity = city;
        this.matchLocality = locality;
        this.matchPhone = phone;
    }
}
