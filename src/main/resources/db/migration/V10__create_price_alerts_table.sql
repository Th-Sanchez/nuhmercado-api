CREATE TABLE price_alerts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    canonical_product_id UUID NOT NULL REFERENCES canonical_products (id) ON DELETE CASCADE,
    product_variant_id UUID REFERENCES product_variants (id) ON DELETE CASCADE,
    target_normalized_price NUMERIC(12, 4) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    last_triggered_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_price_alerts_target CHECK (target_normalized_price > 0)
);

CREATE INDEX idx_price_alerts_user_active ON price_alerts (user_id, active, created_at DESC);
CREATE INDEX idx_price_alerts_canonical ON price_alerts (canonical_product_id);
