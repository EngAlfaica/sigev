-- Dados de demonstracao (sem credenciais).
-- O primeiro ADMIN sera criado por um procedimento proprio na Fase 3.
-- Executar:  psql -U sigev_user -h localhost -d sigev_db -f database/seed.sql

INSERT INTO categorias (nome, descricao) VALUES
    ('Bebidas',   'Sumos, aguas e refrigerantes'),
    ('Mercearia', 'Arroz, oleo, acucar e similares'),
    ('Higiene',   'Produtos de higiene pessoal');

INSERT INTO produtos (codigo, nome, descricao, preco_venda, quantidade_stock, stock_minimo, categoria_id) VALUES
    ('BEB001', 'Agua mineral 1,5L', NULL,                 35.00, 100, 20, (SELECT id FROM categorias WHERE nome = 'Bebidas')),
    ('BEB002', 'Sumo de laranja 1L', 'Sumo natural',      75.00,  40, 10, (SELECT id FROM categorias WHERE nome = 'Bebidas')),
    ('MER001', 'Arroz 5kg',          NULL,               450.00,  25,  5, (SELECT id FROM categorias WHERE nome = 'Mercearia')),
    ('MER002', 'Oleo vegetal 1L',    NULL,               160.00,   3,  5, (SELECT id FROM categorias WHERE nome = 'Mercearia')),
    ('HIG001', 'Sabonete',           NULL,                30.00,  60, 15, (SELECT id FROM categorias WHERE nome = 'Higiene'));

INSERT INTO clientes (nome, telefone, email) VALUES
    ('Cliente Exemplo', '840000000', 'exemplo@email.test');