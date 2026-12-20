CREATE TABLE store_reviews (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id UUID NOT NULL REFERENCES stores (id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    cleanliness_rating SMALLINT NOT NULL,
    infrastructure_rating SMALLINT NOT NULL,
    product_quality_rating SMALLINT NOT NULL,
    service_checkout_rating SMALLINT NOT NULL,
    overall_rating NUMERIC(3, 2) NOT NULL,
    comment VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_store_reviews_store_user UNIQUE (store_id, user_id),
    CONSTRAINT chk_store_reviews_cleanliness CHECK (cleanliness_rating BETWEEN 1 AND 5),
    CONSTRAINT chk_store_reviews_infrastructure CHECK (infrastructure_rating BETWEEN 1 AND 5),
    CONSTRAINT chk_store_reviews_quality CHECK (product_quality_rating BETWEEN 1 AND 5),
    CONSTRAINT chk_store_reviews_service CHECK (service_checkout_rating BETWEEN 1 AND 5),
    CONSTRAINT chk_store_reviews_overall CHECK (overall_rating BETWEEN 1.00 AND 5.00)
);

CREATE INDEX idx_store_reviews_store_updated ON store_reviews (store_id, updated_at DESC);
CREATE INDEX idx_store_reviews_user ON store_reviews (user_id);
