INSERT INTO stores (id, name, chain_name, cnpj, address, city, state, latitude, longitude, active)
VALUES
    ('11111111-1111-4111-8111-000000000001', 'Coop — Av. Goiás', 'Coop', NULL, 'Av. Goiás, 1500 — Barcelona', 'São Caetano do Sul', 'SP', -23.619920, -46.565340, TRUE),
    ('11111111-1111-4111-8111-000000000002', 'Coop — Av. Presidente Kennedy', 'Coop', NULL, 'Av. Presidente Kennedy, 2800 — Olímpico', 'São Caetano do Sul', 'SP', -23.628840, -46.567910, TRUE),
    ('11111111-1111-4111-8111-000000000003', 'Joanin — Santa Paula', 'Joanin', NULL, 'Rua Oswaldo Cruz, 535 — Santa Paula', 'São Caetano do Sul', 'SP', -23.617750, -46.568120, TRUE),
    ('11111111-1111-4111-8111-000000000004', 'Sonda — ParkShopping São Caetano', 'Sonda', NULL, 'Alameda Terracota, 545 — Cerâmica', 'São Caetano do Sul', 'SP', -23.627120, -46.578910, TRUE),
    ('11111111-1111-4111-8111-000000000005', 'Pão de Açúcar — Santa Paula', 'Pão de Açúcar', NULL, 'Rua Amazonas, 800 — Santa Paula', 'São Caetano do Sul', 'SP', -23.619180, -46.572450, TRUE),
    ('11111111-1111-4111-8111-000000000006', 'Assaí Atacadista — Guido Aliberti', 'Assaí', NULL, 'Av. Guido Aliberti, 2245 — Jardim São Caetano', 'São Caetano do Sul', 'SP', -23.635210, -46.582470, TRUE),
    ('11111111-1111-4111-8111-000000000007', 'Carrefour — Av. dos Estados', 'Carrefour', NULL, 'Av. dos Estados, 2195 — Fundação', 'São Caetano do Sul', 'SP', -23.607940, -46.568610, TRUE),
    ('11111111-1111-4111-8111-000000000008', 'Hirota — Santa Paula', 'Hirota', NULL, 'Rua Visconde de Inhaúma, 450 — Santa Paula', 'São Caetano do Sul', 'SP', -23.621350, -46.569840, TRUE)
ON CONFLICT (id) DO NOTHING;
