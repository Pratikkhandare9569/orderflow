INSERT INTO products (id, sku, name, price) VALUES
    ('11111111-1111-1111-1111-111111111111', 'KB-001',  'Mechanical Keyboard', 79.99),
    ('22222222-2222-2222-2222-222222222222', 'MS-001',  'Wireless Mouse',      24.50),
    ('33333333-3333-3333-3333-333333333333', 'MN-27-4K', '27-inch 4K Monitor', 329.00);

INSERT INTO inventory_items (sku, available_quantity) VALUES
    ('KB-001',   10),
    ('MS-001',   25),
    ('MN-27-4K',  3);
