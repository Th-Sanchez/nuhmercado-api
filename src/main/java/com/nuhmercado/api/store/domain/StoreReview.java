package com.nuhmercado.api.store.domain;

import com.nuhmercado.api.user.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "store_reviews")
public class StoreReview {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "store_id", nullable = false)
    private Store store;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "cleanliness_rating", nullable = false)
    private short cleanlinessRating;

    @Column(name = "infrastructure_rating", nullable = false)
    private short infrastructureRating;

    @Column(name = "product_quality_rating", nullable = false)
    private short productQualityRating;

    @Column(name = "service_checkout_rating", nullable = false)
    private short serviceCheckoutRating;

    @Column(name = "overall_rating", nullable = false, precision = 3, scale = 2)
    private BigDecimal overallRating;

    @Column(name = "comment", length = 500)
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected StoreReview() {
    }

    public StoreReview(
            Store store,
            User user,
            int cleanlinessRating,
            int infrastructureRating,
            int productQualityRating,
            int serviceCheckoutRating,
            String comment
    ) {
        this.store = store;
        this.user = user;
        updateRatings(
                cleanlinessRating,
                infrastructureRating,
                productQualityRating,
                serviceCheckoutRating,
                comment
        );
    }

    public void updateRatings(
            int cleanlinessRating,
            int infrastructureRating,
            int productQualityRating,
            int serviceCheckoutRating,
            String comment
    ) {
        this.cleanlinessRating = (short) cleanlinessRating;
        this.infrastructureRating = (short) infrastructureRating;
        this.productQualityRating = (short) productQualityRating;
        this.serviceCheckoutRating = (short) serviceCheckoutRating;
        this.overallRating = calculateOverallRating(
                cleanlinessRating,
                infrastructureRating,
                productQualityRating,
                serviceCheckoutRating
        );
        this.comment = comment;
    }

    public static BigDecimal calculateOverallRating(
            int cleanliness,
            int infrastructure,
            int productQuality,
            int serviceCheckout
    ) {
        int sum = cleanliness + infrastructure + productQuality + serviceCheckout;
        return BigDecimal.valueOf(sum)
                .divide(BigDecimal.valueOf(4), 2, RoundingMode.HALF_UP);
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

    public Store getStore() {
        return store;
    }

    public User getUser() {
        return user;
    }

    public short getCleanlinessRating() {
        return cleanlinessRating;
    }

    public short getInfrastructureRating() {
        return infrastructureRating;
    }

    public short getProductQualityRating() {
        return productQualityRating;
    }

    public short getServiceCheckoutRating() {
        return serviceCheckoutRating;
    }

    public BigDecimal getOverallRating() {
        return overallRating;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
