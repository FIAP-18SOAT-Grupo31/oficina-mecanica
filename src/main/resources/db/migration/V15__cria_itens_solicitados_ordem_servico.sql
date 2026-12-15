CREATE TABLE ordem_servico_servicos_solicitados (
    ordem_servico_id   UUID NOT NULL REFERENCES ordens_servico (id),
    catalogo_servico_id UUID NOT NULL
);

CREATE INDEX idx_os_servicos_solicitados ON ordem_servico_servicos_solicitados (ordem_servico_id);

CREATE TABLE ordem_servico_pecas_solicitadas (
    ordem_servico_id   UUID    NOT NULL REFERENCES ordens_servico (id),
    produto_estoque_id UUID    NOT NULL,
    quantidade         INTEGER NOT NULL
);

CREATE INDEX idx_os_pecas_solicitadas ON ordem_servico_pecas_solicitadas (ordem_servico_id);
