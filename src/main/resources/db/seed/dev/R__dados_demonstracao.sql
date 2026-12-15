INSERT INTO clientes (id, nome, documento, email, telefone, rua, numero, complemento, bairro, cidade, cep, estado)
VALUES ('0192f0a0-0000-7000-8000-0000000000d1', 'Maria da Silva', '52998224725', 'maria@exemplo.com', '11999990000',
        'Rua das Flores', '123', NULL, 'Centro', 'São Paulo', '01001000', 'SP')
ON CONFLICT (id) DO NOTHING;

INSERT INTO veiculos (id, cliente_id, placa, marca, modelo, ano)
VALUES ('0192f0a0-0000-7000-8000-0000000000e1', '0192f0a0-0000-7000-8000-0000000000d1', 'ABC1D23', 'Fiat', 'Argo', 2022)
ON CONFLICT (id) DO NOTHING;

INSERT INTO ordens_servico (id, cliente_id, veiculo_id, relato_problema, status, data_abertura, codigo_acesso)
VALUES ('0192f0a0-0000-7000-8000-0000000000a1', '0192f0a0-0000-7000-8000-0000000000d1',
        '0192f0a0-0000-7000-8000-0000000000e1', 'Barulho na suspensão dianteira', 'AGUARDANDO_APROVACAO',
        CURRENT_TIMESTAMP - INTERVAL '2 hours', 'DEMO12')
    ON CONFLICT (id) DO NOTHING;

INSERT INTO historico_status_ordem_servico (id, ordem_servico_id, status_anterior, status_novo, data_transicao)
VALUES ('0192f0a0-0000-7000-8000-0000000000a1', '0192f0a0-0000-7000-8000-0000000000a1', NULL, 'RECEBIDA',
        CURRENT_TIMESTAMP - INTERVAL '2 hours'),
       ('0192f0a0-0000-7000-8000-0000000000a2', '0192f0a0-0000-7000-8000-0000000000a1', 'RECEBIDA',
        'EM_DIAGNOSTICO', CURRENT_TIMESTAMP - INTERVAL '90 minutes'),
       ('0192f0a0-0000-7000-8000-0000000000a3', '0192f0a0-0000-7000-8000-0000000000a1', 'EM_DIAGNOSTICO',
        'AGUARDANDO_APROVACAO', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

INSERT INTO orcamentos (id, ordem_servico_id, valor_total, status, data_criacao, data_validade)
VALUES ('0192f0a0-0000-7000-8000-000000000001', '0192f0a0-0000-7000-8000-0000000000a1', 360.00, 'PENDENTE',
        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '7 days')
ON CONFLICT (id) DO NOTHING;

INSERT INTO orcamento_itens_servico (id, orcamento_id, catalogo_servico_id, descricao, valor_mao_de_obra)
VALUES ('0192f0a0-0000-7000-8000-000000000011', '0192f0a0-0000-7000-8000-000000000001',
        '0192f0a0-0000-7000-8000-0000000000b1', 'Troca de óleo', 200.00)
ON CONFLICT (id) DO NOTHING;

INSERT INTO orcamento_itens_peca (id, orcamento_id, produto_estoque_id, nome_peca, quantidade, valor_unitario)
VALUES ('0192f0a0-0000-7000-8000-000000000021', '0192f0a0-0000-7000-8000-000000000001',
        '0192f0a0-0000-7000-8000-0000000000c1', 'Óleo 5W30 (litro)', 4, 40.00)
ON CONFLICT (id) DO NOTHING;

-- OS finalizadas (ciclo de vida completo) para demonstração de histórico
INSERT INTO ordens_servico (id, cliente_id, veiculo_id, relato_problema, status, data_abertura, data_conclusao, codigo_acesso)
VALUES ('0192f0a0-0000-7000-8000-0000000000f1', '0192f0a0-0000-7000-8000-0000000000d1',
        '0192f0a0-0000-7000-8000-0000000000e1', 'Vazamento no radiador', 'FINALIZADA',
        CURRENT_TIMESTAMP - INTERVAL '3 days', CURRENT_TIMESTAMP - INTERVAL '2 days 16 hours', 'DEMO34'),
       ('0192f0a0-0000-7000-8000-0000000000f2', '0192f0a0-0000-7000-8000-0000000000d1',
        '0192f0a0-0000-7000-8000-0000000000e1', 'Pastilhas de freio dianteiras desgastadas', 'FINALIZADA',
        CURRENT_TIMESTAMP - INTERVAL '7 days', CURRENT_TIMESTAMP - INTERVAL '6 days 16 hours', 'DEMO56')
ON CONFLICT (id) DO NOTHING;

INSERT INTO historico_status_ordem_servico (id, ordem_servico_id, status_anterior, status_novo, data_transicao)
VALUES ('0192f0a0-0000-7000-8000-000000000f12', '0192f0a0-0000-7000-8000-0000000000f1', NULL, 'RECEBIDA',
        CURRENT_TIMESTAMP - INTERVAL '3 days'),
       ('0192f0a0-0000-7000-8000-000000000f13', '0192f0a0-0000-7000-8000-0000000000f1', 'RECEBIDA', 'EM_DIAGNOSTICO',
        CURRENT_TIMESTAMP - INTERVAL '2 days 23 hours'),
       ('0192f0a0-0000-7000-8000-000000000f14', '0192f0a0-0000-7000-8000-0000000000f1', 'EM_DIAGNOSTICO', 'AGUARDANDO_APROVACAO',
        CURRENT_TIMESTAMP - INTERVAL '2 days 22 hours'),
       ('0192f0a0-0000-7000-8000-000000000f15', '0192f0a0-0000-7000-8000-0000000000f1', 'AGUARDANDO_APROVACAO', 'APROVADA',
        CURRENT_TIMESTAMP - INTERVAL '2 days 20 hours'),
       ('0192f0a0-0000-7000-8000-000000000f16', '0192f0a0-0000-7000-8000-0000000000f1', 'APROVADA', 'EM_EXECUCAO',
        CURRENT_TIMESTAMP - INTERVAL '2 days 18 hours'),
       ('0192f0a0-0000-7000-8000-000000000f17', '0192f0a0-0000-7000-8000-0000000000f1', 'EM_EXECUCAO', 'FINALIZADA',
        CURRENT_TIMESTAMP - INTERVAL '2 days 16 hours'),
       ('0192f0a0-0000-7000-8000-000000000f21', '0192f0a0-0000-7000-8000-0000000000f2', NULL, 'RECEBIDA',
        CURRENT_TIMESTAMP - INTERVAL '7 days'),
       ('0192f0a0-0000-7000-8000-000000000f22', '0192f0a0-0000-7000-8000-0000000000f2', 'RECEBIDA', 'EM_DIAGNOSTICO',
        CURRENT_TIMESTAMP - INTERVAL '6 days 23 hours'),
       ('0192f0a0-0000-7000-8000-000000000f23', '0192f0a0-0000-7000-8000-0000000000f2', 'EM_DIAGNOSTICO', 'AGUARDANDO_APROVACAO',
        CURRENT_TIMESTAMP - INTERVAL '6 days 22 hours'),
       ('0192f0a0-0000-7000-8000-000000000f24', '0192f0a0-0000-7000-8000-0000000000f2', 'AGUARDANDO_APROVACAO', 'APROVADA',
        CURRENT_TIMESTAMP - INTERVAL '6 days 20 hours'),
       ('0192f0a0-0000-7000-8000-000000000f25', '0192f0a0-0000-7000-8000-0000000000f2', 'APROVADA', 'EM_EXECUCAO',
        CURRENT_TIMESTAMP - INTERVAL '6 days 18 hours'),
       ('0192f0a0-0000-7000-8000-000000000f26', '0192f0a0-0000-7000-8000-0000000000f2', 'EM_EXECUCAO', 'FINALIZADA',
        CURRENT_TIMESTAMP - INTERVAL '6 days 16 hours')
ON CONFLICT (id) DO NOTHING;

INSERT INTO servicos (id, nome, descricao, valor_mao_de_obra)
VALUES ('0192f0a0-0000-7000-8000-0000000000b1', 'Troca de óleo', 'Troca do óleo do motor e do filtro de óleo', 200.00)
ON CONFLICT (id) DO NOTHING;

-- Peça do orçamento de demonstração, com as 4 unidades reservadas.
INSERT INTO produtos_estoque (id, nome_peca, quantidade_disponivel, quantidade_reservada, valor_unitario)
VALUES ('0192f0a0-0000-7000-8000-0000000000c1', 'ÓLEO 5W30 (LITRO)', 20, 4, 40.00)
ON CONFLICT (id) DO NOTHING;

-- Catálogo e estoque adicionais para testes
INSERT INTO servicos (id, nome, descricao, valor_mao_de_obra)
VALUES ('0192f0a0-0000-7000-8000-0000000000b2', 'Alinhamento e balanceamento', 'Alinhamento e balanceamento das quatro rodas', 120.00),
       ('0192f0a0-0000-7000-8000-0000000000b3', 'Revisão de freios', 'Inspeção e troca de pastilhas', 180.00)
ON CONFLICT (id) DO NOTHING;

INSERT INTO produtos_estoque (id, nome_peca, quantidade_disponivel, quantidade_reservada, valor_unitario)
VALUES ('0192f0a0-0000-7000-8000-0000000000c2', 'FILTRO DE ÓLEO', 15, 0, 35.00),
       ('0192f0a0-0000-7000-8000-0000000000c3', 'PASTILHA DE FREIO DIANTEIRA', 8, 0, 150.00),
       ('0192f0a0-0000-7000-8000-0000000000c4', 'CORREIA DENTADA', 0, 0, 120.00)
ON CONFLICT (id) DO NOTHING;

-- Segundo cliente e veículo
INSERT INTO clientes (id, nome, documento, email, telefone, rua, numero, complemento, bairro, cidade, cep, estado)
VALUES ('0192f0a0-0000-7000-8000-0000000000d2', 'João Pereira', '11144477735', 'joao@exemplo.com', '11988880000',
        'Av. Paulista', '1000', 'Apto 12', 'Bela Vista', 'São Paulo', '01310100', 'SP')
ON CONFLICT (id) DO NOTHING;

INSERT INTO veiculos (id, cliente_id, placa, marca, modelo, ano)
VALUES ('0192f0a0-0000-7000-8000-0000000000e2', '0192f0a0-0000-7000-8000-0000000000d2', 'XYZ9K88', 'Honda', 'Civic', 2020)
ON CONFLICT (id) DO NOTHING;

-- OS em vários status para testar a listagem priorizada
INSERT INTO ordens_servico (id, cliente_id, veiculo_id, relato_problema, status, data_abertura, data_conclusao, codigo_acesso)
VALUES ('0192f0a0-0000-7000-8000-0000000000a2', '0192f0a0-0000-7000-8000-0000000000d2',
        '0192f0a0-0000-7000-8000-0000000000e2', 'Revisão preventiva: óleo e filtro', 'RECEBIDA',
        CURRENT_TIMESTAMP - INTERVAL '5 hours', NULL, 'DEMO21'),
       ('0192f0a0-0000-7000-8000-0000000000a3', '0192f0a0-0000-7000-8000-0000000000d2',
        '0192f0a0-0000-7000-8000-0000000000e2', 'Barulho estranho no motor', 'RECEBIDA',
        CURRENT_TIMESTAMP - INTERVAL '4 hours', NULL, 'DEMO22'),
       ('0192f0a0-0000-7000-8000-0000000000a4', '0192f0a0-0000-7000-8000-0000000000d1',
        '0192f0a0-0000-7000-8000-0000000000e1', 'Carro puxando para a direita', 'EM_DIAGNOSTICO',
        CURRENT_TIMESTAMP - INTERVAL '1 day', NULL, 'DEMO23'),
       ('0192f0a0-0000-7000-8000-0000000000a5', '0192f0a0-0000-7000-8000-0000000000d1',
        '0192f0a0-0000-7000-8000-0000000000e1', 'Troca de pastilhas', 'EM_EXECUCAO',
        CURRENT_TIMESTAMP - INTERVAL '2 days', NULL, 'DEMO24'),
       ('0192f0a0-0000-7000-8000-0000000000a6', '0192f0a0-0000-7000-8000-0000000000d2',
        '0192f0a0-0000-7000-8000-0000000000e2', 'Cliente desistiu do serviço', 'CANCELADA',
        CURRENT_TIMESTAMP - INTERVAL '4 days', CURRENT_TIMESTAMP - INTERVAL '3 days', 'DEMO25'),
       ('0192f0a0-0000-7000-8000-0000000000a7', '0192f0a0-0000-7000-8000-0000000000d2',
        '0192f0a0-0000-7000-8000-0000000000e2', 'Pedido com item removido do catálogo (teste de 409)', 'EM_DIAGNOSTICO',
        CURRENT_TIMESTAMP - INTERVAL '3 hours', NULL, 'DEMO26')
ON CONFLICT (id) DO NOTHING;

INSERT INTO historico_status_ordem_servico (id, ordem_servico_id, status_anterior, status_novo, data_transicao)
VALUES ('0192f0a0-0000-7000-8000-000000001a21', '0192f0a0-0000-7000-8000-0000000000a2', NULL, 'RECEBIDA', CURRENT_TIMESTAMP - INTERVAL '5 hours'),
       ('0192f0a0-0000-7000-8000-000000001a31', '0192f0a0-0000-7000-8000-0000000000a3', NULL, 'RECEBIDA', CURRENT_TIMESTAMP - INTERVAL '4 hours'),
       ('0192f0a0-0000-7000-8000-000000001a41', '0192f0a0-0000-7000-8000-0000000000a4', NULL, 'RECEBIDA', CURRENT_TIMESTAMP - INTERVAL '1 day'),
       ('0192f0a0-0000-7000-8000-000000001a42', '0192f0a0-0000-7000-8000-0000000000a4', 'RECEBIDA', 'EM_DIAGNOSTICO', CURRENT_TIMESTAMP - INTERVAL '23 hours'),
       ('0192f0a0-0000-7000-8000-000000001a51', '0192f0a0-0000-7000-8000-0000000000a5', NULL, 'RECEBIDA', CURRENT_TIMESTAMP - INTERVAL '2 days'),
       ('0192f0a0-0000-7000-8000-000000001a52', '0192f0a0-0000-7000-8000-0000000000a5', 'RECEBIDA', 'EM_DIAGNOSTICO', CURRENT_TIMESTAMP - INTERVAL '47 hours'),
       ('0192f0a0-0000-7000-8000-000000001a53', '0192f0a0-0000-7000-8000-0000000000a5', 'EM_DIAGNOSTICO', 'AGUARDANDO_APROVACAO', CURRENT_TIMESTAMP - INTERVAL '46 hours'),
       ('0192f0a0-0000-7000-8000-000000001a54', '0192f0a0-0000-7000-8000-0000000000a5', 'AGUARDANDO_APROVACAO', 'APROVADA', CURRENT_TIMESTAMP - INTERVAL '45 hours'),
       ('0192f0a0-0000-7000-8000-000000001a55', '0192f0a0-0000-7000-8000-0000000000a5', 'APROVADA', 'EM_EXECUCAO', CURRENT_TIMESTAMP - INTERVAL '44 hours'),
       ('0192f0a0-0000-7000-8000-000000001a61', '0192f0a0-0000-7000-8000-0000000000a6', NULL, 'RECEBIDA', CURRENT_TIMESTAMP - INTERVAL '4 days'),
       ('0192f0a0-0000-7000-8000-000000001a62', '0192f0a0-0000-7000-8000-0000000000a6', 'RECEBIDA', 'CANCELADA', CURRENT_TIMESTAMP - INTERVAL '3 days'),
       ('0192f0a0-0000-7000-8000-000000001a71', '0192f0a0-0000-7000-8000-0000000000a7', NULL, 'RECEBIDA', CURRENT_TIMESTAMP - INTERVAL '3 hours'),
       ('0192f0a0-0000-7000-8000-000000001a72', '0192f0a0-0000-7000-8000-0000000000a7', 'RECEBIDA', 'EM_DIAGNOSTICO', CURRENT_TIMESTAMP - INTERVAL '2 hours')
ON CONFLICT (id) DO NOTHING;

-- Itens solicitados na abertura: a2 (óleo + filtro, válidos) e a7 (serviço inexistente)
INSERT INTO ordem_servico_servicos_solicitados (ordem_servico_id, catalogo_servico_id)
SELECT v.os, v.servico FROM (VALUES
    (CAST('0192f0a0-0000-7000-8000-0000000000a2' AS UUID), CAST('0192f0a0-0000-7000-8000-0000000000b1' AS UUID)),
    (CAST('0192f0a0-0000-7000-8000-0000000000a7' AS UUID), CAST('0192f0a0-0000-7000-8000-00000000dead' AS UUID))
) AS v(os, servico)
WHERE NOT EXISTS (SELECT 1 FROM ordem_servico_servicos_solicitados s
                  WHERE s.ordem_servico_id = v.os AND s.catalogo_servico_id = v.servico);

INSERT INTO ordem_servico_pecas_solicitadas (ordem_servico_id, produto_estoque_id, quantidade)
SELECT v.os, v.peca, v.qtd FROM (VALUES
    (CAST('0192f0a0-0000-7000-8000-0000000000a2' AS UUID), CAST('0192f0a0-0000-7000-8000-0000000000c2' AS UUID), 1)
) AS v(os, peca, qtd)
WHERE NOT EXISTS (SELECT 1 FROM ordem_servico_pecas_solicitadas p
                  WHERE p.ordem_servico_id = v.os AND p.produto_estoque_id = v.peca);
