CREATE TABLE receipts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    store_id UUID REFERENCES stores (id) ON DELETE SET NULL,
    access_key VARCHAR(44),
    purchased_at TIMESTAMPTZ,
    total_amount NUMERIC(12, 2),
    source_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PROCESSING',
    raw_payload_json JSONB,
    failure_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_receipts_access_key CHECK (access_key IS NULL OR access_key ~ '^[0-9]{44}$'),
    CONSTRAINT chk_receipts_total_amount CHECK (total_amount IS NULL OR total_amount >= 0),
    CONSTRAINT chk_receipts_source_type CHECK (source_type IN ('QR_AND_PHOTO', 'PHOTO_ONLY')),
    CONSTRAINT chk_receipts_status CHECK (status IN ('PROCESSING', 'PENDING_REVIEW', 'CONFIRMED', 'FAILED'))
);

CREATE UNIQUE INDEX uq_receipts_access_key ON receipts (access_key) WHERE access_key IS NOT NULL;
CREATE INDEX idx_receipts_user_purchased ON receipts (user_id, purchased_at DESC NULLS LAST, created_at DESC);
CREATE INDEX idx_receipts_store ON receipts (store_id);

CREATE TABLE receipt_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    receipt_id UUID NOT NULL REFERENCES receipts (id) ON DELETE CASCADE,
    line_number INTEGER NOT NULL,
    raw_code TEXT,
    raw_description TEXT NOT NULL,
    quantity NUMERIC(12, 3) NOT NULL,
    unit VARCHAR(20),
    unit_price NUMERIC(12, 4) NOT NULL,
    discount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_price NUMERIC(12, 2) NOT NULL,
    product_variant_id UUID REFERENCES product_variants (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_receipt_items_line_number CHECK (line_number > 0),
    CONSTRAINT chk_receipt_items_qty CHECK (quantity > 0),
    CONSTRAINT chk_receipt_items_unit_price CHECK (unit_price >= 0),
    CONSTRAINT chk_receipt_items_discount CHECK (discount >= 0),
    CONSTRAINT chk_receipt_items_total_price CHECK (total_price >= 0)
);

CREATE INDEX idx_receipt_items_receipt ON receipt_items (receipt_id, line_number ASC);
CREATE INDEX idx_receipt_items_variant ON receipt_items (product_variant_id);

CREATE TABLE store_item_aliases (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id UUID NOT NULL REFERENCES stores (id) ON DELETE CASCADE,
    raw_code TEXT,
    raw_description TEXT NOT NULL,
    product_variant_id UUID NOT NULL REFERENCES product_variants (id) ON DELETE CASCADE,
    confidence NUMERIC(5, 4) NOT NULL DEFAULT 1.0000,
    verified_by_user BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_store_item_aliases_confidence CHECK (confidence >= 0 AND confidence <= 1)
);

CREATE UNIQUE INDEX uq_store_item_aliases_code
    ON store_item_aliases (store_id, raw_code)
    WHERE raw_code IS NOT NULL;

CREATE UNIQUE INDEX uq_store_item_aliases_desc
    ON store_item_aliases (store_id, LOWER(raw_description))
    WHERE raw_code IS NULL;

CREATE INDEX idx_store_item_aliases_store_desc ON store_item_aliases (store_id, LOWER(raw_description));
CREATE INDEX idx_store_item_aliases_variant ON store_item_aliases (product_variant_id);

CREATE TABLE price_observations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id UUID NOT NULL REFERENCES stores (id) ON DELETE CASCADE,
    product_variant_id UUID NOT NULL REFERENCES product_variants (id) ON DELETE CASCADE,
    receipt_id UUID REFERENCES receipts (id) ON DELETE SET NULL,
    price NUMERIC(12, 2) NOT NULL,
    normalized_unit_price NUMERIC(12, 4) NOT NULL,
    is_promo BOOLEAN NOT NULL DEFAULT FALSE,
    source VARCHAR(20) NOT NULL,
    observed_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_price_obs_price CHECK (price > 0),
    CONSTRAINT chk_price_obs_normalized CHECK (normalized_unit_price > 0),
    CONSTRAINT chk_price_obs_source CHECK (source IN ('RECEIPT_SCAN', 'MANUAL', 'FLYER_OCR', 'EXTERNAL_API'))
);

CREATE INDEX idx_price_obs_latest ON price_observations (store_id, product_variant_id, observed_at DESC);
CREATE INDEX idx_price_obs_variant_observed ON price_observations (product_variant_id, observed_at DESC);
