package com.nuhmercado.api.shoppinglist.domain;

import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "shopping_list_items")
public class ShoppingListItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shopping_list_id", nullable = false)
    private ShoppingList shoppingList;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "canonical_product_id", nullable = false)
    private CanonicalProduct canonicalProduct;

    @Column(name = "desired_quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal desiredQuantity;

    @Column(name = "desired_unit", nullable = false, length = 10)
    private String desiredUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "preference_mode", nullable = false, length = 30)
    private PreferenceMode preferenceMode = PreferenceMode.CHEAPEST;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "preferred_brands", nullable = false, columnDefinition = "jsonb")
    private List<String> preferredBrands = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "preferred_variant_id")
    private ProductVariant preferredVariant;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ShoppingListItemStatus status = ShoppingListItemStatus.PENDING;

    @Column(name = "bought_at")
    private Instant boughtAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShoppingListItem() {
    }

    public ShoppingListItem(
            ShoppingList shoppingList,
            CanonicalProduct canonicalProduct,
            BigDecimal desiredQuantity,
            String desiredUnit,
            PreferenceMode preferenceMode,
            List<String> preferredBrands,
            ProductVariant preferredVariant
    ) {
        this.shoppingList = shoppingList;
        this.canonicalProduct = canonicalProduct;
        this.desiredQuantity = desiredQuantity;
        this.desiredUnit = desiredUnit;
        this.preferenceMode = preferenceMode;
        this.preferredBrands = new ArrayList<>(preferredBrands);
        this.preferredVariant = preferredVariant;
        this.status = ShoppingListItemStatus.PENDING;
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

    public ShoppingList getShoppingList() {
        return shoppingList;
    }

    public CanonicalProduct getCanonicalProduct() {
        return canonicalProduct;
    }

    public BigDecimal getDesiredQuantity() {
        return desiredQuantity;
    }

    public void setDesiredQuantity(BigDecimal desiredQuantity) {
        this.desiredQuantity = desiredQuantity;
    }

    public String getDesiredUnit() {
        return desiredUnit;
    }

    public void setDesiredUnit(String desiredUnit) {
        this.desiredUnit = desiredUnit;
    }

    public PreferenceMode getPreferenceMode() {
        return preferenceMode;
    }

    public void setPreferenceMode(PreferenceMode preferenceMode) {
        this.preferenceMode = preferenceMode;
    }

    public List<String> getPreferredBrands() {
        return preferredBrands;
    }

    public void setPreferredBrands(List<String> preferredBrands) {
        this.preferredBrands = new ArrayList<>(preferredBrands);
    }

    public ProductVariant getPreferredVariant() {
        return preferredVariant;
    }

    public void setPreferredVariant(ProductVariant preferredVariant) {
        this.preferredVariant = preferredVariant;
    }

    public ShoppingListItemStatus getStatus() {
        return status;
    }

    public void setStatus(ShoppingListItemStatus status) {
        this.status = status;
    }

    public Instant getBoughtAt() {
        return boughtAt;
    }

    public void setBoughtAt(Instant boughtAt) {
        this.boughtAt = boughtAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
