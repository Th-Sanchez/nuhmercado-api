CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT NOT NULL,
    email TEXT NOT NULL,
    password_hash TEXT NOT NULL,
    default_latitude NUMERIC(9, 6),
    default_longitude NUMERIC(9, 6),
    cost_per_km NUMERIC(10, 2) NOT NULL DEFAULT 1.50,
    time_penalty_per_min NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    max_radius_km NUMERIC(6, 2) NOT NULL DEFAULT 5.00,
    min_split_savings NUMERIC(10, 2) NOT NULL DEFAULT 20.00,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_users_default_latitude CHECK (default_latitude IS NULL OR (default_latitude >= -90 AND default_latitude <= 90)),
    CONSTRAINT chk_users_default_longitude CHECK (default_longitude IS NULL OR (default_longitude >= -180 AND default_longitude <= 180)),
    CONSTRAINT chk_users_cost_per_km CHECK (cost_per_km >= 0),
    CONSTRAINT chk_users_time_penalty_per_min CHECK (time_penalty_per_min >= 0),
    CONSTRAINT chk_users_max_radius_km CHECK (max_radius_km > 0),
    CONSTRAINT chk_users_min_split_savings CHECK (min_split_savings >= 0)
);

CREATE UNIQUE INDEX uq_users_email_lower ON users (LOWER(email));
