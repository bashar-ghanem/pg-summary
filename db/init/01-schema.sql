-- Schema for a small online shop.

CREATE TABLE customers (
    id         SERIAL PRIMARY KEY,
    name       TEXT        NOT NULL,
    email      TEXT        NOT NULL UNIQUE,
    country    TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE products (
    id       SERIAL PRIMARY KEY,
    name     TEXT          NOT NULL,
    category TEXT          NOT NULL,
    price    NUMERIC(10,2) NOT NULL CHECK (price > 0)
);

CREATE TABLE orders (
    id          SERIAL PRIMARY KEY,
    customer_id INT         NOT NULL REFERENCES customers(id),
    status      TEXT        NOT NULL CHECK (status IN ('pending', 'paid', 'shipped', 'cancelled')),
    ordered_at  TIMESTAMPTZ NOT NULL
);

-- One row per product in an order. unit_price is copied from the product at
-- order time, so later price changes don't rewrite history.
CREATE TABLE order_items (
    order_id   INT           NOT NULL REFERENCES orders(id),
    product_id INT           NOT NULL REFERENCES products(id),
    quantity   INT           NOT NULL CHECK (quantity > 0),
    unit_price NUMERIC(10,2) NOT NULL,
    PRIMARY KEY (order_id, product_id)
);

CREATE INDEX orders_customer_id_idx ON orders (customer_id);
CREATE INDEX orders_ordered_at_idx  ON orders (ordered_at);
