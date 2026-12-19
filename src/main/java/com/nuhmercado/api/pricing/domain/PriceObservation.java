package com.nuhmercado.api.pricing.domain;

import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.store.domain.Store;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "price_observations")
public class PriceObservation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "store_id", nullable = false)
    private Store store;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_variant_id", nullable = false)
    private ProductVariant productVariant;

    @Column(name = "receipt_id")
    private UUID receiptId;

    @Column(name = "price", nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "normalized_unit_price", nullable = false, precision = 12, scale = 4)
    private BigDecimal normalizedUnitPrice;

    @Column(name = "is_promo", nullable = false)
    private boolean promo;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private PriceSource source;

    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PriceObservation() {
    }

    public PriceObservation(
            Store store,
            ProductVariant productVariant,
            UUID receiptId,
            BigDecimal price,
            BigDecimal normalizedUnitPrice,
            boolean promo,
            PriceSource source,
            Instant observedAt
    ) {
        this.store = store;
        this.productVariant = productVariant;
        this.receiptId = receiptId;
        this.price = price;
        this.normalizedUnitPrice = normalizedUnitPrice;
        this.promo = promo;
        this.source = source;
        this.observedAt = observedAt;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Store getStore() {
        return store;
    }

    public ProductVariant getProductVariant() {
        return productVariant;
    }

    public UUID getReceiptId() {
        return receiptId;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getNormalizedUnitPrice() {
        return normalizedUnitPrice;
    }

    public boolean isPromo() {
        return promo;
    }

    public PriceSource getSource() {
        return source;
    }

    public Instant getObservedAt() {
        return observedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
