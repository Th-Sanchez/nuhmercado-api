package com.nuhmercado.api.flyer.domain;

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
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "flyer_import_items")
public class FlyerImportItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "flyer_import_id", nullable = false)
    private FlyerImport flyerImport;

    @Column(name = "line_number", nullable = false)
    private int lineNumber;

    @Column(name = "raw_description", nullable = false)
    private String rawDescription;

    @Column(name = "promo_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal promoPrice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_variant_id")
    private ProductVariant productVariant;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected FlyerImportItem() {
    }

    public FlyerImportItem(
            FlyerImport flyerImport,
            int lineNumber,
            String rawDescription,
            BigDecimal promoPrice,
            ProductVariant productVariant
    ) {
        this.flyerImport = flyerImport;
        this.lineNumber = lineNumber;
        this.rawDescription = rawDescription;
        this.promoPrice = promoPrice;
        this.productVariant = productVariant;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public FlyerImport getFlyerImport() {
        return flyerImport;
    }

    public int getLineNumber() {
        return lineNumber;
    }

    public String getRawDescription() {
        return rawDescription;
    }

    public BigDecimal getPromoPrice() {
        return promoPrice;
    }

    public ProductVariant getProductVariant() {
        return productVariant;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
