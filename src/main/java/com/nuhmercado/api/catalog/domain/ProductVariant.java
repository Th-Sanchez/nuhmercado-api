package com.nuhmercado.api.catalog.domain;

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
@Table(name = "product_variants")
public class ProductVariant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "canonical_product_id", nullable = false)
    private CanonicalProduct canonicalProduct;

    @Column(name = "brand", nullable = false, columnDefinition = "text")
    private String brand;

    @Column(name = "variant_name", nullable = false, columnDefinition = "text")
    private String variantName;

    @Column(name = "package_quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal packageQuantity;

    @Column(name = "package_unit", nullable = false, length = 10)
    private String packageUnit;

    @Column(name = "base_quantity", nullable = false, precision = 12, scale = 4)
    private BigDecimal baseQuantity;

    @Column(name = "ean", length = 14)
    private String ean;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ProductVariant() {
    }

    public ProductVariant(
            CanonicalProduct canonicalProduct,
            String brand,
            String variantName,
            BigDecimal packageQuantity,
            String packageUnit,
            BigDecimal baseQuantity,
            String ean
    ) {
        this.canonicalProduct = canonicalProduct;
        this.brand = brand;
        this.variantName = variantName;
        this.packageQuantity = packageQuantity;
        this.packageUnit = packageUnit;
        this.baseQuantity = baseQuantity;
        this.ean = ean;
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

    public CanonicalProduct getCanonicalProduct() {
        return canonicalProduct;
    }

    public String getBrand() {
        return brand;
    }

    public String getVariantName() {
        return variantName;
    }

    public BigDecimal getPackageQuantity() {
        return packageQuantity;
    }

    public String getPackageUnit() {
        return packageUnit;
    }

    public BigDecimal getBaseQuantity() {
        return baseQuantity;
    }

    public String getEan() {
        return ean;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
