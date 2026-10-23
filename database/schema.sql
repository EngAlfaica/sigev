-- =====================================================================
-- SIGEV - Esquema da base de dados (PostgreSQL 16+)
-- Executar DENTRO da base sigev_db:
--   psql -U sigev_user -h localhost -d sigev_db -f database/schema.sql
-- =====================================================================

-- Sequencia para o numero legivel da venda (V000001, V000002, ...)
CREATE SEQUENCE seq_numero_venda START 1;

-- ---------------------------------------------------------------------
-- utilizadores
-- ---------------------------------------------------------------------
CREATE TABLE utilizadores (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome_utilizador     VARCHAR(50)  NOT NULL UNIQUE,
    nome_completo       VARCHAR(120) NOT NULL,
    palavra_passe_hash  VARCHAR(100) NOT NULL,
    perfil              VARCHAR(20)  NOT NULL,
    activo              BOOLEAN      NOT NULL DEFAULT TRUE,
    data_registo        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_utilizadores_perfil CHECK (perfil IN ('ADMIN', 'VENDEDOR'))
);

-- ---------------------------------------------------------------------
-- categorias (1 categoria -> N produtos)
-- ---------------------------------------------------------------------
CREATE TABLE categorias (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome          VARCHAR(80)  NOT NULL,
    descricao     VARCHAR(255),
    activo        BOOLEAN      NOT NULL DEFAULT TRUE,
    data_registo  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
-- Nome unico sem distinguir maiusculas de minusculas
CREATE UNIQUE INDEX ux_categorias_nome ON categorias (LOWER(nome));

-- ---------------------------------------------------------------------
-- produtos
-- ---------------------------------------------------------------------
CREATE TABLE produtos (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo            VARCHAR(40)   NOT NULL UNIQUE,
    nome              VARCHAR(120)  NOT NULL,
    descricao         VARCHAR(500),
    preco_venda       NUMERIC(12,2) NOT NULL,
    quantidade_stock  INTEGER       NOT NULL DEFAULT 0,
    stock_minimo      INTEGER       NOT NULL DEFAULT 0,
    categoria_id      BIGINT        NOT NULL REFERENCES categorias (id),
    activo            BOOLEAN       NOT NULL DEFAULT TRUE,
    data_registo      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_produtos_preco   CHECK (preco_venda > 0),
    CONSTRAINT ck_produtos_stock   CHECK (quantidade_stock >= 0),
    CONSTRAINT ck_produtos_minimo  CHECK (stock_minimo >= 0)
);
CREATE INDEX ix_produtos_categoria ON produtos (categoria_id);
CREATE INDEX ix_produtos_nome      ON produtos (LOWER(nome));

-- ---------------------------------------------------------------------
-- clientes
-- ---------------------------------------------------------------------
CREATE TABLE clientes (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome          VARCHAR(120) NOT NULL,
    telefone      VARCHAR(30),
    email         VARCHAR(120),
    activo        BOOLEAN      NOT NULL DEFAULT TRUE,
    data_registo  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX ix_clientes_nome ON clientes (LOWER(nome));

-- ---------------------------------------------------------------------
-- vendas (cliente_id e opcional: venda a cliente ocasional)
-- ---------------------------------------------------------------------
CREATE TABLE vendas (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    numero_venda  VARCHAR(20) NOT NULL UNIQUE
                  DEFAULT ('V' || LPAD(NEXTVAL('seq_numero_venda')::TEXT, 6, '0')),
    data_venda    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    total         NUMERIC(14,2) NOT NULL,
    estado        VARCHAR(15) NOT NULL DEFAULT 'CONCLUIDA',
    cliente_id    BIGINT REFERENCES clientes (id),
    utilizador_id BIGINT NOT NULL REFERENCES utilizadores (id),
    CONSTRAINT ck_vendas_total  CHECK (total >= 0),
    CONSTRAINT ck_vendas_estado CHECK (estado IN ('CONCLUIDA', 'ANULADA'))
);
CREATE INDEX ix_vendas_data       ON vendas (data_venda);
CREATE INDEX ix_vendas_cliente    ON vendas (cliente_id);
CREATE INDEX ix_vendas_utilizador ON vendas (utilizador_id);

-- ---------------------------------------------------------------------
-- itens_venda (guarda o preco unitario HISTORICO)
-- ---------------------------------------------------------------------
CREATE TABLE itens_venda (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    venda_id        BIGINT        NOT NULL REFERENCES vendas (id),
    produto_id      BIGINT        NOT NULL REFERENCES produtos (id),
    quantidade      INTEGER       NOT NULL,
    preco_unitario  NUMERIC(12,2) NOT NULL,
    subtotal        NUMERIC(14,2) NOT NULL,
    CONSTRAINT ck_itens_quantidade CHECK (quantidade > 0),
    CONSTRAINT ck_itens_preco      CHECK (preco_unitario > 0),
    CONSTRAINT ck_itens_subtotal   CHECK (subtotal >= 0),
    CONSTRAINT ux_itens_venda_produto UNIQUE (venda_id, produto_id)
);
CREATE INDEX ix_itens_venda   ON itens_venda (venda_id);
CREATE INDEX ix_itens_produto ON itens_venda (produto_id);

-- ---------------------------------------------------------------------
-- movimentos_stock (historico de entradas, saidas e ajustes)
-- quantidade e sempre positiva; o tipo indica o sentido do movimento.
-- ---------------------------------------------------------------------
CREATE TABLE movimentos_stock (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    produto_id       BIGINT       NOT NULL REFERENCES produtos (id),
    tipo             VARCHAR(10)  NOT NULL,
    quantidade       INTEGER      NOT NULL,
    stock_anterior   INTEGER      NOT NULL,
    stock_posterior  INTEGER      NOT NULL,
    motivo           VARCHAR(200),
    venda_id         BIGINT REFERENCES vendas (id),
    utilizador_id    BIGINT       NOT NULL REFERENCES utilizadores (id),
    data_movimento   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_mov_tipo       CHECK (tipo IN ('ENTRADA', 'SAIDA', 'AJUSTE')),
    CONSTRAINT ck_mov_quantidade CHECK (quantidade > 0),
    CONSTRAINT ck_mov_stock      CHECK (stock_anterior >= 0 AND stock_posterior >= 0)
);
CREATE INDEX ix_mov_produto ON movimentos_stock (produto_id);
CREATE INDEX ix_mov_venda   ON movimentos_stock (venda_id);
CREATE INDEX ix_mov_data    ON movimentos_stock (data_movimento);