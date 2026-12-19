CREATE TABLE flyer_imports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    store_id UUID NOT NULL REFERENCES stores (id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING_REVIEW',
    valid_until DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_flyer_imports_status CHECK (status IN ('PENDING_REVIEW', 'CONFIRMED', 'FAILED'))
);

CREATE INDEX idx_flyer_imports_user_created ON flyer_imports (user_id, created_at DESC);
CREATE INDEX idx_flyer_imports_store ON flyer_imports (store_id);

CREATE TABLE flyer_import_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    flyer_import_id UUID NOT NULL REFERENCES flyer_imports (id) ON DELETE CASCADE,
    line_number INTEGER NOT NULL,
    raw_description TEXT NOT NULL,
    promo_price NUMERIC(12, 2) NOT NULL,
    product_variant_id UUID REFERENCES product_variants (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_flyer_import_items_line_number CHECK (line_number > 0),
    CONSTRAINT chk_flyer_import_items_promo_price CHECK (promo_price > 0)
);

CREATE INDEX idx_flyer_import_items_flyer ON flyer_import_items (flyer_import_id, line_number ASC);
CREATE INDEX idx_flyer_import_items_variant ON flyer_import_items (product_variant_id);
