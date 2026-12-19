package com.nuhmercado.api.insights.domain;

import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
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
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "price_alerts")
public class PriceAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "canonical_product_id", nullable = false)
    private CanonicalProduct canonicalProduct;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_variant_id")
    private ProductVariant productVariant;

    @Column(name = "target_normalized_price", nullable = false, precision = 12, scale = 4)
    private BigDecimal targetNormalizedPrice;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "last_triggered_at")
    private Instant lastTriggeredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PriceAlert() {
    }

    public PriceAlert(
            UUID userId,
            CanonicalProduct canonicalProduct,
            ProductVariant productVariant,
            BigDecimal targetNormalizedPrice
    ) {
        this.userId = userId;
        this.canonicalProduct = canonicalProduct;
        this.productVariant = productVariant;
        this.targetNormalizedPrice = targetNormalizedPrice;
        this.active = true;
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

    public UUID getUserId() {
        return userId;
    }

    public CanonicalProduct getCanonicalProduct() {
        return canonicalProduct;
    }

    public ProductVariant getProductVariant() {
        return productVariant;
    }

    public BigDecimal getTargetNormalizedPrice() {
        return targetNormalizedPrice;
    }

    public void setTargetNormalizedPrice(BigDecimal targetNormalizedPrice) {
        this.targetNormalizedPrice = targetNormalizedPrice;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getLastTriggeredAt() {
        return lastTriggeredAt;
    }

    public void setLastTriggeredAt(Instant lastTriggeredAt) {
        this.lastTriggeredAt = lastTriggeredAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
