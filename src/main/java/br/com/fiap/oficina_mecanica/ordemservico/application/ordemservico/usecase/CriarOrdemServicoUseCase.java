package br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.usecase;

import br.com.fiap.oficina_mecanica.compartilhado.application.PublicadorEventos;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RecursoNaoEncontradoException;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RegraNegocioException;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.ItemServicoInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.usecase.ReservaDePecas;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto.CriarOrdemServicoInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto.CriarOrdemServicoOutput;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto.PecaSolicitadaInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.usecase.VerificadorVeiculo.VeiculoCadastrado;
import br.com.fiap.oficina_mecanica.ordemservico.domain.evento.OrdemServicoCriada;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.ItemPecaSolicitada;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServicoRepository;
import br.com.fiap.oficina_mecanica.servico.domain.ServicoRepository;
import com.github.f4b6a3.uuid.UuidCreator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CriarOrdemServicoUseCase {

    private final VerificadorCliente verificadorCliente;
    private final VerificadorVeiculo verificadorVeiculo;
    private final OrdemServicoRepository repository;
    private final PublicadorEventos publicador;
    private final ServicoRepository servicoRepository;
    private final ReservaDePecas reservaDePecas;

    public CriarOrdemServicoUseCase(VerificadorCliente verificadorCliente, VerificadorVeiculo verificadorVeiculo,
                                    OrdemServicoRepository repository, PublicadorEventos publicador,
                                    ServicoRepository servicoRepository, ReservaDePecas reservaDePecas) {
        this.servicoRepository = servicoRepository;
        this.reservaDePecas = reservaDePecas;
        this.verificadorCliente = verificadorCliente;
        this.verificadorVeiculo = verificadorVeiculo;
        this.repository = repository;
        this.publicador = publicador;
    }

    @Transactional
    public CriarOrdemServicoOutput execute(CriarOrdemServicoInput input) {
        UUID clienteId = identificarCliente(input);
        VeiculoCadastrado veiculo = identificarVeiculo(input);

        if (!veiculo.clienteId().equals(clienteId)) {
            throw new RegraNegocioException("O veículo informado não pertence ao cliente.");
        }

        List<UUID> servicos = validarServicos(input.servicos());
        List<ItemPecaSolicitada> pecas = validarPecas(input.pecas());

        OrdemServico ordemServico = new OrdemServico(
                UuidCreator.getTimeOrderedEpoch(), clienteId, veiculo.id(), input.relatoProblema(), servicos, pecas);

        OrdemServico ordemServicoSalva = repository.salvar(ordemServico);

        publicador.publicar(new OrdemServicoCriada(ordemServicoSalva.getId(), ordemServicoSalva.getCodigoAcesso()));

        return new CriarOrdemServicoOutput(ordemServicoSalva.getId());
    }

    private List<UUID> validarServicos(List<ItemServicoInput> itens) {
        if (itens == null) {
            return List.of();
        }
        return itens.stream().map(ItemServicoInput::catalogoServicoId).distinct().peek(id -> {
            if (!servicoRepository.existePorId(id)) {
                throw new RecursoNaoEncontradoException("Serviço não encontrado no catálogo: " + id);
            }
        }).toList();
    }

    // Só confere a existência: a reserva de estoque acontece ao gerar o orçamento.
    private List<ItemPecaSolicitada> validarPecas(List<PecaSolicitadaInput> itens) {
        if (itens == null) {
            return List.of();
        }
        return itens.stream().map(item -> {
            if (!reservaDePecas.existe(item.produtoEstoqueId())) {
                throw new RecursoNaoEncontradoException("Peça não encontrada no estoque: " + item.produtoEstoqueId());
            }
            return new ItemPecaSolicitada(item.produtoEstoqueId(), item.quantidade());
        }).toList();
    }

    private UUID identificarCliente(CriarOrdemServicoInput input) {
        if (input.clienteId() != null) {
            if (!verificadorCliente.existe(input.clienteId())) {
                throw new RecursoNaoEncontradoException("Cliente não encontrado.");
            }
            return input.clienteId();
        }
        return verificadorCliente.buscarIdPorDocumento(normalizar(input.documentoCliente()))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente não encontrado para o CPF/CNPJ informado."));
    }

    private VeiculoCadastrado identificarVeiculo(CriarOrdemServicoInput input) {
        if (input.veiculoId() != null) {
            return verificadorVeiculo.buscarPorId(input.veiculoId())
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Veículo não encontrado."));
        }
        return verificadorVeiculo.buscarPorPlaca(normalizar(input.placaVeiculo()))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Veículo não encontrado para a placa informada."));
    }

    private static String normalizar(String valor) {
        return valor.replaceAll("[^a-zA-Z0-9]", "").toUpperCase();
    }
}
