package com.nuhmercado.api.receipt.domain;

import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.store.domain.Store;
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
@Table(name = "store_item_aliases")
public class StoreItemAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "store_id", nullable = false)
    private Store store;

    @Column(name = "raw_code", columnDefinition = "text")
    private String rawCode;

    @Column(name = "raw_description", nullable = false, columnDefinition = "text")
    private String rawDescription;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_variant_id", nullable = false)
    private ProductVariant productVariant;

    @Column(name = "confidence", nullable = false, precision = 5, scale = 4)
    private BigDecimal confidence = new BigDecimal("1.0000");

    @Column(name = "verified_by_user", nullable = false)
    private boolean verifiedByUser;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected StoreItemAlias() {
    }

    public StoreItemAlias(
            Store store,
            String rawCode,
            String rawDescription,
            ProductVariant productVariant,
            BigDecimal confidence,
            boolean verifiedByUser
    ) {
        this.store = store;
        this.rawCode = rawCode;
        this.rawDescription = rawDescription;
        this.productVariant = productVariant;
        this.confidence = confidence != null ? confidence : new BigDecimal("1.0000");
        this.verifiedByUser = verifiedByUser;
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

    public String getRawCode() {
        return rawCode;
    }

    public String getRawDescription() {
        return rawDescription;
    }

    public void setRawDescription(String rawDescription) {
        this.rawDescription = rawDescription;
    }

    public ProductVariant getProductVariant() {
        return productVariant;
    }

    public void setProductVariant(ProductVariant productVariant) {
        this.productVariant = productVariant;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public void setConfidence(BigDecimal confidence) {
        this.confidence = confidence;
    }

    public boolean isVerifiedByUser() {
        return verifiedByUser;
    }

    public void setVerifiedByUser(boolean verifiedByUser) {
        this.verifiedByUser = verifiedByUser;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
