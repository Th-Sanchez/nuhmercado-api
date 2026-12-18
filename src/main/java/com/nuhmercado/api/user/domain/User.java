package com.nuhmercado.api.user.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "name", nullable = false, columnDefinition = "text")
    private String name;

    @Column(name = "email", nullable = false, columnDefinition = "text")
    private String email;

    @Column(name = "password_hash", nullable = false, columnDefinition = "text")
    private String passwordHash;

    @Column(name = "default_latitude", precision = 9, scale = 6)
    private BigDecimal defaultLatitude;

    @Column(name = "default_longitude", precision = 9, scale = 6)
    private BigDecimal defaultLongitude;

    @Column(name = "cost_per_km", nullable = false, precision = 10, scale = 2)
    private BigDecimal costPerKm = new BigDecimal("1.50");

    @Column(name = "time_penalty_per_min", nullable = false, precision = 10, scale = 2)
    private BigDecimal timePenaltyPerMin = new BigDecimal("0.00");

    @Column(name = "max_radius_km", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxRadiusKm = new BigDecimal("5.00");

    @Column(name = "min_split_savings", nullable = false, precision = 10, scale = 2)
    private BigDecimal minSplitSavings = new BigDecimal("20.00");

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected User() {
    }

    public User(String name, String email, String passwordHash) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public BigDecimal getDefaultLatitude() {
        return defaultLatitude;
    }

    public void setDefaultLatitude(BigDecimal defaultLatitude) {
        this.defaultLatitude = defaultLatitude;
    }

    public BigDecimal getDefaultLongitude() {
        return defaultLongitude;
    }

    public void setDefaultLongitude(BigDecimal defaultLongitude) {
        this.defaultLongitude = defaultLongitude;
    }

    public BigDecimal getCostPerKm() {
        return costPerKm;
    }

    public void setCostPerKm(BigDecimal costPerKm) {
        this.costPerKm = costPerKm;
    }

    public BigDecimal getTimePenaltyPerMin() {
        return timePenaltyPerMin;
    }

    public void setTimePenaltyPerMin(BigDecimal timePenaltyPerMin) {
        this.timePenaltyPerMin = timePenaltyPerMin;
    }

    public BigDecimal getMaxRadiusKm() {
        return maxRadiusKm;
    }

    public void setMaxRadiusKm(BigDecimal maxRadiusKm) {
        this.maxRadiusKm = maxRadiusKm;
    }

    public BigDecimal getMinSplitSavings() {
        return minSplitSavings;
    }

    public void setMinSplitSavings(BigDecimal minSplitSavings) {
        this.minSplitSavings = minSplitSavings;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
