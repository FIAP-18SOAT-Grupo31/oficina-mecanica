package br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento;

import br.com.fiap.oficina_mecanica.compartilhado.domain.Horario;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.ConflitoException;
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
import java.util.stream.Collectors;

public class Orcamento {
    private static final String EXPIRADO_NAO_PODE_SER_APROVADO = "O orçamento está expirado e não pode ser aprovado.";

    private UUID id;
    private UUID ordemServicoId;
    private List<ItemServico> servicos;
    private List<ItemPeca> pecas;
    private List<ItemServico> servicosRecusados;
    private List<ItemPeca> pecasRecusadas;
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
        this.servicosRecusados = new ArrayList<>();
        this.pecasRecusadas = new ArrayList<>();
        this.dataCriacao = Horario.agora();
        this.dataValidade = dataValidade;
        this.status = StatusOrcamento.PENDENTE;
    }

    public Orcamento(UUID id, UUID ordemServicoId, LocalDateTime dataCriacao, LocalDateTime dataValidade, StatusOrcamento status, List<ItemServico> servicos, List<ItemPeca> pecas) {
        this(id, ordemServicoId, dataCriacao, dataValidade, status, servicos, pecas, List.of(), List.of(), null);
    }

    public Orcamento(UUID id, UUID ordemServicoId, LocalDateTime dataCriacao, LocalDateTime dataValidade, StatusOrcamento status,
                     List<ItemServico> servicos, List<ItemPeca> pecas,
                     List<ItemServico> servicosRecusados, List<ItemPeca> pecasRecusadas, Long versao) {
        this.versao = versao;
        this.id = id;
        this.ordemServicoId = ordemServicoId;
        this.dataCriacao = dataCriacao;
        this.dataValidade = dataValidade;
        this.status = status;
        this.servicos = new ArrayList<>(servicos);
        this.pecas = new ArrayList<>(pecas);
        this.servicosRecusados = new ArrayList<>(servicosRecusados);
        this.pecasRecusadas = new ArrayList<>(pecasRecusadas);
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
            throw new RegraNegocioException(EXPIRADO_NAO_PODE_SER_APROVADO);
        }

        Set<UUID> servicosInformados = idsInformados(servicosRecusadosIds);
        Set<UUID> pecasInformadas = idsInformados(pecasRecusadasIds);
        validarPertencimento(servicosInformados, pecasInformadas);

        if (servicosInformados.isEmpty() && pecasInformadas.isEmpty()) {
            this.status = StatusOrcamento.APROVADO;
            return List.of();
        }

        List<ItemServico> servicosQueSaem = this.servicos.stream()
                .filter(s -> servicosInformados.contains(s.catalogoServicoId()))
                .toList();
        List<ItemPeca> pecasQueSaem = this.pecas.stream()
                .filter(p -> pecasInformadas.contains(p.produtoEstoqueId()))
                .toList();
        this.servicos.removeAll(servicosQueSaem);
        this.pecas.removeAll(pecasQueSaem);
        this.servicosRecusados.addAll(servicosQueSaem);
        this.pecasRecusadas.addAll(pecasQueSaem);

        this.status = this.servicos.isEmpty() && this.pecas.isEmpty()
                ? StatusOrcamento.REJEITADO
                : StatusOrcamento.APROVADO_PARCIALMENTE;

        return pecasQueSaem;
    }

    public boolean aprovacaoJaRegistrada(List<UUID> servicosRecusadosIds, List<UUID> pecasRecusadasIds) {
        if (this.status == StatusOrcamento.PENDENTE) {
            return false;
        }
        if (this.status == StatusOrcamento.EXPIRADO) {
            throw new RegraNegocioException(EXPIRADO_NAO_PODE_SER_APROVADO);
        }

        Set<UUID> servicosInformados = idsInformados(servicosRecusadosIds);
        Set<UUID> pecasInformadas = idsInformados(pecasRecusadasIds);
        validarPertencimento(servicosInformados, pecasInformadas);

        if (!mesmaAprovacao(servicosInformados, pecasInformadas)) {
            throw new ConflitoException("O orçamento já foi " + decisaoRegistrada()
                    + " e a aprovação enviada é diferente da decisão registrada.");
        }
        return true;
    }

    public boolean rejeicaoJaRegistrada() {
        return switch (this.status) {
            case PENDENTE -> false;
            case REJEITADO -> true;
            case EXPIRADO -> throw new RegraNegocioException("O orçamento está expirado e não pode ser rejeitado.");
            case APROVADO, APROVADO_PARCIALMENTE -> throw new ConflitoException("O orçamento já foi "
                    + decisaoRegistrada() + " e não pode ser rejeitado.");
        };
    }

    private boolean mesmaAprovacao(Set<UUID> servicosInformados, Set<UUID> pecasInformadas) {
        boolean aprovaTudo = servicosInformados.isEmpty() && pecasInformadas.isEmpty();
        return switch (this.status) {
            case APROVADO -> aprovaTudo;
            case APROVADO_PARCIALMENTE -> servicosInformados.equals(idsDeServicos(this.servicosRecusados))
                    && pecasInformadas.equals(idsDePecas(this.pecasRecusadas));
            case REJEITADO -> !aprovaTudo
                    && servicosInformados.equals(idsDeServicos(todosOsServicos()))
                    && pecasInformadas.equals(idsDePecas(todasAsPecas()));
            default -> false;
        };
    }

    private String decisaoRegistrada() {
        return switch (this.status) {
            case APROVADO_PARCIALMENTE -> "aprovado parcialmente";
            case REJEITADO -> "rejeitado";
            default -> "aprovado";
        };
    }

    private void validarPertencimento(Set<UUID> servicosInformados, Set<UUID> pecasInformadas) {
        validarPertencimento(servicosInformados, idsDeServicos(todosOsServicos()), "O serviço");
        validarPertencimento(pecasInformadas, idsDePecas(todasAsPecas()), "A peça");
    }

    private List<ItemServico> todosOsServicos() {
        List<ItemServico> todos = new ArrayList<>(this.servicos);
        todos.addAll(this.servicosRecusados);
        return todos;
    }

    private List<ItemPeca> todasAsPecas() {
        List<ItemPeca> todas = new ArrayList<>(this.pecas);
        todas.addAll(this.pecasRecusadas);
        return todas;
    }

    private static Set<UUID> idsDeServicos(List<ItemServico> itens) {
        return itens.stream().map(ItemServico::catalogoServicoId).collect(Collectors.toSet());
    }

    private static Set<UUID> idsDePecas(List<ItemPeca> itens) {
        return itens.stream().map(ItemPeca::produtoEstoqueId).collect(Collectors.toSet());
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

    private static void validarPertencimento(Set<UUID> recusados, Set<UUID> doOrcamento, String item) {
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
    public List<ItemServico> getServicosRecusados() { return Collections.unmodifiableList(servicosRecusados); }
    public List<ItemPeca> getPecasRecusadas() { return Collections.unmodifiableList(pecasRecusadas); }
}