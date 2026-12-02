-- Sample data. Fixed seed + hash-based picks, so every fresh database
-- gets exactly the same rows (stable output and tests).

INSERT INTO customers (name, email, country, created_at) VALUES
    ('Lina Haddad',    'lina@example.com',    'Lebanon',      '2025-09-03'),
    ('Omar Khalil',    'omar@example.com',    'Jordan',       '2025-10-11'),
    ('Sara Mansour',   'sara@example.com',    'UAE',          '2025-10-27'),
    ('Karim Nassar',   'karim@example.com',   'Lebanon',      '2025-11-15'),
    ('Maya Aziz',      'maya@example.com',    'Egypt',        '2025-12-02'),
    ('Yousef Saleh',   'yousef@example.com',  'Saudi Arabia', '2025-12-20'),
    ('Rana Farah',     'rana@example.com',    'UAE',          '2026-01-08'),
    ('Tarek Daher',    'tarek@example.com',   'Jordan',       '2026-02-14');

INSERT INTO products (name, category, price) VALUES
    ('Wireless Mouse',       'Electronics',  24.99),
    ('Mechanical Keyboard',  'Electronics',  89.00),
    ('USB-C Hub',            'Electronics',  39.50),
    ('Clojure for the Brave','Books',        32.00),
    ('Designing Data Apps',  'Books',        45.00),
    ('Desk Lamp',            'Home',         29.90),
    ('Coffee Grinder',       'Home',         64.00),
    ('Yoga Mat',             'Sports',       22.00),
    ('Running Shoes',        'Sports',      110.00),
    ('Water Bottle',         'Sports',       15.50);

-- 200 orders spread over the first half of 2026.
-- setseed makes random() return the same sequence on every run.
SELECT setseed(0.42);

INSERT INTO orders (customer_id, status, ordered_at)
SELECT
    1 + floor(random() * 8)::int,
    -- weighted: mostly paid/shipped, some pending, a few cancelled
    (ARRAY['paid', 'paid', 'paid', 'shipped', 'shipped', 'pending', 'cancelled'])[1 + floor(random() * 7)::int],
    timestamptz '2026-01-01 00:00:00+00' + random() * interval '181 days'
FROM generate_series(1, 200);

-- 1 to 3 different products per order. Ordering products by md5(order id + product id)
-- shuffles them differently for each order, but the same way every time.
INSERT INTO order_items (order_id, product_id, quantity, unit_price)
SELECT o.id, p.id, 1 + (o.id + p.id) % 3, p.price
FROM orders o
CROSS JOIN LATERAL (
    SELECT id, price
    FROM products
    ORDER BY md5(o.id || '-' || id)
    LIMIT 1 + o.id % 3
) p;
