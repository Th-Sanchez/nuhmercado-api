CREATE TABLE shopping_lists (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_shopping_lists_status CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);

CREATE INDEX idx_shopping_lists_user_status ON shopping_lists (user_id, status, updated_at DESC);

CREATE TABLE shopping_list_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    shopping_list_id UUID NOT NULL REFERENCES shopping_lists (id) ON DELETE CASCADE,
    canonical_product_id UUID NOT NULL REFERENCES canonical_products (id) ON DELETE RESTRICT,
    desired_quantity NUMERIC(12, 3) NOT NULL DEFAULT 1.000,
    desired_unit VARCHAR(10) NOT NULL,
    preference_mode VARCHAR(30) NOT NULL DEFAULT 'CHEAPEST',
    preferred_brands JSONB NOT NULL DEFAULT '[]'::jsonb,
    preferred_variant_id UUID REFERENCES product_variants (id) ON DELETE SET NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    bought_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_sli_desired_qty CHECK (desired_quantity > 0),
    CONSTRAINT chk_sli_desired_unit CHECK (desired_unit IN ('g', 'kg', 'ml', 'L', 'un')),
    CONSTRAINT chk_sli_preference_mode CHECK (preference_mode IN ('CHEAPEST', 'SPECIFIC_BRANDS', 'SPECIFIC_VARIANT')),
    CONSTRAINT chk_sli_status CHECK (status IN ('PENDING', 'BOUGHT'))
);

CREATE INDEX idx_sli_list_status ON shopping_list_items (shopping_list_id, status, created_at ASC);
CREATE INDEX idx_sli_canonical_product ON shopping_list_items (canonical_product_id);
