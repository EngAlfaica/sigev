-- =====================================================================
-- SIGEV - Dados de demonstracao (PostgreSQL)
-- Executar DEPOIS do schema.sql, uma unica vez, na base sigev_db:
--   psql -U sigev_user -h localhost -d sigev_db -f database/seed.sql
-- Nao cria utilizadores: o primeiro administrador cria-se ao arrancar a aplicacao.
-- =====================================================================

INSERT INTO categorias (nome, descricao) VALUES
    ('Cozinha',       'Fogoes, micro-ondas e pequenos aparelhos de cozinha'),
    ('Refrigeracao',  'Frigorificos e congeladores'),
    ('Climatizacao',  'Ventoinhas e aparelhos de ar'),
    ('Roupa',         'Ferros de engomar e acessorios')
ON CONFLICT DO NOTHING;

INSERT INTO produtos (codigo, nome, descricao, preco_venda, quantidade_stock, stock_minimo, categoria_id) VALUES
    ('FOG-001', 'Fogao 4 bicos',            'Fogao a gas com forno',          12500.00,  8, 2, (SELECT id FROM categorias WHERE LOWER(nome) = 'cozinha')),
    ('MIC-001', 'Micro-ondas 20 L',         'Micro-ondas com grill',           5800.00, 10, 3, (SELECT id FROM categorias WHERE LOWER(nome) = 'cozinha')),
    ('LIQ-001', 'Liquidificador 1.5 L',     'Copo de vidro, 2 velocidades',    1850.00, 25, 5, (SELECT id FROM categorias WHERE LOWER(nome) = 'cozinha')),
    ('BAT-001', 'Batedeira',                'Batedeira de bancada',            3400.00,  6, 3, (SELECT id FROM categorias WHERE LOWER(nome) = 'cozinha')),
    ('CHA-001', 'Chaleira electrica',       'Chaleira de 1.7 L',                950.00, 30, 8, (SELECT id FROM categorias WHERE LOWER(nome) = 'cozinha')),
    ('FRI-001', 'Frigorifico 2 portas',     'Frigorifico duplex',             38500.00,  3, 2, (SELECT id FROM categorias WHERE LOWER(nome) = 'refrigeracao')),
    ('CON-001', 'Arca congeladora',         'Arca horizontal de 200 L',       24900.00,  1, 2, (SELECT id FROM categorias WHERE LOWER(nome) = 'refrigeracao')),
    ('VEN-001', 'Ventoinha de pe',          'Ventoinha com 3 velocidades',     2300.00, 12, 4, (SELECT id FROM categorias WHERE LOWER(nome) = 'climatizacao')),
    ('FER-001', 'Ferro de engomar a vapor', 'Base antiaderente',               1200.00, 18, 5, (SELECT id FROM categorias WHERE LOWER(nome) = 'roupa'))
ON CONFLICT DO NOTHING;

INSERT INTO clientes (nome, telefone, email) VALUES
    ('Ana Machava',         '+258 84 000 0001', 'ana.machava@exemplo.com'),
    ('Carlos Sitoe',        '+258 84 000 0002', NULL),
    ('Mercearia Boa Vista', '+258 84 000 0003', 'contacto@exemplo.com');