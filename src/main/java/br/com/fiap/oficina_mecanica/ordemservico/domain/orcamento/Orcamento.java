package br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento;

import br.com.fiap.oficina_mecanica.compartilhado.domain.Horario;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RegraNegocioException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class Orcamento {
    private UUID id;
    private UUID ordemServicoId;
    private List<ItemServico> servicos;
    private List<ItemPeca> pecas;
    private LocalDateTime dataCriacao;
    private LocalDateTime dataValidade;
    private StatusOrcamento status;
    private Long versao;

    public Orcamento(UUID id, UUID ordemServicoId, LocalDateTime dataValidade) {
        if (id == null) {
            throw new IllegalArgumentException("O ID do orçamento não pode ser nulo.");
        }
        this.id = id;
        this.ordemServicoId = ordemServicoId;
        this.servicos = new ArrayList<>();
        this.pecas = new ArrayList<>();
        this.dataCriacao = Horario.agora();
        this.dataValidade = dataValidade;
        this.status = StatusOrcamento.PENDENTE;
    }

    public Orcamento(UUID id, UUID ordemServicoId, LocalDateTime dataCriacao, LocalDateTime dataValidade, StatusOrcamento status, List<ItemServico> servicos, List<ItemPeca> pecas) {
        this(id, ordemServicoId, dataCriacao, dataValidade, status, servicos, pecas, null);
    }

    public Orcamento(UUID id, UUID ordemServicoId, LocalDateTime dataCriacao, LocalDateTime dataValidade, StatusOrcamento status, List<ItemServico> servicos, List<ItemPeca> pecas, Long versao) {
        this.versao = versao;
        this.id = id;
        this.ordemServicoId = ordemServicoId;
        this.dataCriacao = dataCriacao;
        this.dataValidade = dataValidade;
        this.status = status;
        this.servicos = new ArrayList<>(servicos);
        this.pecas = new ArrayList<>(pecas);
    }

    public static void validarDataValidadeFutura(LocalDateTime dataValidade) {
        if (dataValidade == null || dataValidade.isBefore(Horario.agora())) {
            throw new RegraNegocioException("A data de validade deve ser informada e estar no futuro.");
        }
    }

    public void adicionarServico(ItemServico servico) {
        validarModificacao();
        this.servicos.add(servico);
    }

    public void adicionarPeca(ItemPeca peca) {
        validarModificacao();
        this.pecas.add(peca);
    }

    public BigDecimal calcularValorTotal() {
        BigDecimal totalServicos = servicos.stream()
                .map(ItemServico::valorMaoDeObra)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalPecas = pecas.stream()
                .map(ItemPeca::calcularTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return totalServicos.add(totalPecas);
    }

    public boolean verificarExpiracao() {
        if (this.status == StatusOrcamento.PENDENTE && Horario.agora().isAfter(this.dataValidade)) {
            this.status = StatusOrcamento.EXPIRADO;
            return true;
        }
        return false;
    }

    public boolean aguardandoDecisao() {
        return this.status == StatusOrcamento.PENDENTE && !Horario.agora().isAfter(this.dataValidade);
    }

    public List<ItemPeca> aprovar(List<UUID> servicosRecusadosIds, List<UUID> pecasRecusadasIds) {
        if (this.status != StatusOrcamento.PENDENTE) {
            throw new RegraNegocioException("Apenas orçamentos pendentes podem ser aprovados.");
        }
        if (verificarExpiracao()) {
            throw new RegraNegocioException("O orçamento está expirado e não pode ser aprovado.");
        }

        Set<UUID> servicosRecusados = idsInformados(servicosRecusadosIds);
        Set<UUID> pecasRecusadasInformadas = idsInformados(pecasRecusadasIds);
        validarPertencimento(servicosRecusados, this.servicos.stream().map(ItemServico::catalogoServicoId).toList(), "O serviço");
        validarPertencimento(pecasRecusadasInformadas, this.pecas.stream().map(ItemPeca::produtoEstoqueId).toList(), "A peça");

        if (servicosRecusados.isEmpty() && pecasRecusadasInformadas.isEmpty()) {
            this.status = StatusOrcamento.APROVADO;
            return List.of();
        }

        this.servicos.removeIf(s -> servicosRecusados.contains(s.catalogoServicoId()));
        List<ItemPeca> pecasRecusadas = this.pecas.stream()
                .filter(p -> pecasRecusadasInformadas.contains(p.produtoEstoqueId()))
                .toList();
        this.pecas.removeAll(pecasRecusadas);

        this.status = this.servicos.isEmpty() && this.pecas.isEmpty()
                ? StatusOrcamento.REJEITADO
                : StatusOrcamento.APROVADO_PARCIALMENTE;

        return pecasRecusadas;
    }

    private static Set<UUID> idsInformados(List<UUID> ids) {
        if (ids == null) {
            return Set.of();
        }
        if (ids.stream().anyMatch(Objects::isNull)) {
            throw new RegraNegocioException("A lista de itens recusados não pode conter IDs nulos.");
        }
        return new HashSet<>(ids);
    }

    private static void validarPertencimento(Set<UUID> recusados, List<UUID> doOrcamento, String item) {
        recusados.stream()
                .filter(id -> !doOrcamento.contains(id))
                .findFirst()
                .ifPresent(id -> {
                    throw new RegraNegocioException(item + " " + id + " não pertence ao orçamento.");
                });
    }

    public void rejeitar() {
        if (this.status != StatusOrcamento.PENDENTE) {
            throw new RegraNegocioException("Apenas orçamentos pendentes podem ser rejeitados.");
        }
        this.status = StatusOrcamento.REJEITADO;
    }

    private void validarModificacao() {
        if (this.status != StatusOrcamento.PENDENTE) {
            throw new RegraNegocioException("Não é possível alterar um orçamento que já foi " + this.status);
        }
    }

    public UUID getId() { return id; }
    public UUID getOrdemServicoId() { return ordemServicoId; }
    public LocalDateTime getDataCriacao() { return dataCriacao; }
    public LocalDateTime getDataValidade() { return dataValidade; }
    public StatusOrcamento getStatus() { return status; }
    public Long getVersao() { return versao; }
    public List<ItemServico> getServicos() { return Collections.unmodifiableList(servicos); }
    public List<ItemPeca> getPecas() { return Collections.unmodifiableList(pecas); }
}