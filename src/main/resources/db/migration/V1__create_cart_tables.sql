CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE OR REPLACE FUNCTION update_timestamp()
    RETURNS TRIGGER AS
$$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TABLE carts (
    id                         UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    profile_id                 UUID NOT NULL,
    total_price_amount_minor   BIGINT NOT NULL DEFAULT 0,
    total_price_currency       VARCHAR(3) NOT NULL DEFAULT 'UAH',
    created_at                 TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at                 TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE cart_items (
    id                   UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    cart_id              UUID NOT NULL,
    item_id              VARCHAR(255) NOT NULL,
    name                 VARCHAR(255) NOT NULL,
    price_amount_minor   BIGINT NOT NULL,
    price_currency       VARCHAR(3) NOT NULL,
    quantity             INT NOT NULL,
    store_id             UUID NOT NULL,
    image_url            VARCHAR(1024),
    created_at           TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_cart_items_cart FOREIGN KEY (cart_id) REFERENCES carts (id) ON DELETE CASCADE
);

-- Outbox and idempotency tables
CREATE TABLE outbox_events (
    id             UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    event_type     VARCHAR(100) NOT NULL,
    topic          VARCHAR(100) NOT NULL,
    event_key      VARCHAR(255),
    payload        TEXT NOT NULL,
    correlation_id UUID,
    published      BOOLEAN NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    published_at   TIMESTAMP WITH TIME ZONE
);

CREATE TABLE processed_events (
    event_id     UUID PRIMARY KEY,
    event_type   VARCHAR(100) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Indexes
CREATE INDEX idx_cart_items_cart_id ON cart_items (cart_id);
CREATE INDEX idx_carts_profile_id ON carts (profile_id);

-- Triggers
CREATE TRIGGER update_carts_timestamp BEFORE UPDATE ON carts FOR EACH ROW EXECUTE FUNCTION update_timestamp();
CREATE TRIGGER update_cart_items_timestamp BEFORE UPDATE ON cart_items FOR EACH ROW EXECUTE FUNCTION update_timestamp();
