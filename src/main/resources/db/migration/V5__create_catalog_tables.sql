CREATE TABLE canonical_products (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT NOT NULL,
    category TEXT NOT NULL,
    base_unit VARCHAR(10) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_canonical_products_base_unit CHECK (base_unit IN ('KG', 'L', 'UN'))
);

CREATE UNIQUE INDEX uq_canonical_products_name_lower ON canonical_products (LOWER(name));
CREATE INDEX idx_canonical_products_category ON canonical_products (LOWER(category));
CREATE INDEX idx_canonical_products_name_trgm ON canonical_products USING gin (name gin_trgm_ops);

CREATE TABLE product_variants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    canonical_product_id UUID NOT NULL REFERENCES canonical_products (id) ON DELETE RESTRICT,
    brand TEXT NOT NULL,
    variant_name TEXT NOT NULL,
    package_quantity NUMERIC(12, 3) NOT NULL,
    package_unit VARCHAR(10) NOT NULL,
    base_quantity NUMERIC(12, 4) NOT NULL,
    ean VARCHAR(14),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_product_variants_package_qty CHECK (package_quantity > 0),
    CONSTRAINT chk_product_variants_package_unit CHECK (package_unit IN ('g', 'kg', 'ml', 'L', 'un')),
    CONSTRAINT chk_product_variants_base_qty CHECK (base_quantity > 0),
    CONSTRAINT chk_product_variants_ean CHECK (ean IS NULL OR ean ~ '^[0-9]{8,14}$')
);

CREATE UNIQUE INDEX uq_product_variants_ean ON product_variants (ean) WHERE ean IS NOT NULL;
CREATE INDEX idx_product_variants_canonical_id ON product_variants (canonical_product_id);
CREATE INDEX idx_product_variants_brand_trgm ON product_variants USING gin (brand gin_trgm_ops);
CREATE INDEX idx_product_variants_name_trgm ON product_variants USING gin (variant_name gin_trgm_ops);
