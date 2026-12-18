CREATE TABLE stores (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT NOT NULL,
    chain_name TEXT,
    cnpj VARCHAR(14),
    address TEXT NOT NULL,
    city TEXT NOT NULL,
    state VARCHAR(2) NOT NULL,
    latitude NUMERIC(9, 6),
    longitude NUMERIC(9, 6),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_stores_cnpj_format CHECK (cnpj IS NULL OR cnpj ~ '^[0-9]{14}$'),
    CONSTRAINT chk_stores_state_format CHECK (state ~ '^[A-Z]{2}$'),
    CONSTRAINT chk_stores_latitude CHECK (latitude IS NULL OR (latitude >= -90 AND latitude <= 90)),
    CONSTRAINT chk_stores_longitude CHECK (longitude IS NULL OR (longitude >= -180 AND longitude <= 180))
);

CREATE UNIQUE INDEX uq_stores_cnpj ON stores (cnpj) WHERE cnpj IS NOT NULL;
CREATE INDEX idx_stores_active_city ON stores (active, LOWER(city));
CREATE INDEX idx_stores_name_trgm ON stores USING gin (name gin_trgm_ops);
CREATE INDEX idx_stores_chain_name_trgm ON stores USING gin (chain_name gin_trgm_ops);
