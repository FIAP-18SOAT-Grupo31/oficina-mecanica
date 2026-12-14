package br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.usecase;

import br.com.fiap.oficina_mecanica.compartilhado.application.PublicadorEventos;
import br.com.fiap.oficina_mecanica.compartilhado.domain.Pagina;
import br.com.fiap.oficina_mecanica.compartilhado.domain.Paginacao;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RecursoNaoEncontradoException;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RegraNegocioException;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto.CriarOrdemServicoInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto.CriarOrdemServicoOutput;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.usecase.VerificadorVeiculo.VeiculoCadastrado;
import br.com.fiap.oficina_mecanica.ordemservico.domain.evento.OrdemServicoCriada;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServicoRepository;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.StatusOrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.TempoExecucaoMedio;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto.PecaSolicitadaInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.ItemServicoInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.usecase.ReservaDePecas;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.ItemPecaSolicitada;
import br.com.fiap.oficina_mecanica.servico.domain.ServicoRepository;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CriarOrdemServicoUseCaseTest {

    private static final class OrdemServicoRepositoryEmMemoria implements OrdemServicoRepository {

        private final Map<UUID, OrdemServico> ordens = new HashMap<>();

        @Override
        public OrdemServico salvar(OrdemServico ordemServico) {
            ordens.put(ordemServico.getId(), ordemServico);
            return ordemServico;
        }

        @Override
        public Optional<OrdemServico> buscarPorId(UUID id) {
            return Optional.ofNullable(ordens.get(id));
        }

        @Override
        public Pagina<OrdemServico> listar(StatusOrdemServico status, Paginacao paginacao) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean existePorVeiculoId(UUID veiculoId) {
            return ordens.values().stream().anyMatch(ordem -> ordem.getVeiculoId().equals(veiculoId));
        }

        @Override
        public TempoExecucaoMedio calcularTempoExecucaoMedio() {
            throw new UnsupportedOperationException();
        }
    }

    private static final class CadastroEmMemoria implements VerificadorCliente, VerificadorVeiculo {

        private final Map<UUID, String> documentos = new HashMap<>();
        private final Map<UUID, VeiculoCadastrado> veiculos = new HashMap<>();
        private final Map<String, UUID> placas = new HashMap<>();

        UUID cliente(String documento) {
            UUID id = UUID.randomUUID();
            documentos.put(id, documento);
            return id;
        }

        UUID veiculo(UUID clienteId, String placa) {
            UUID id = UUID.randomUUID();
            veiculos.put(id, new VeiculoCadastrado(id, clienteId));
            placas.put(placa, id);
            return id;
        }

        @Override
        public boolean existe(UUID clienteId) {
            return documentos.containsKey(clienteId);
        }

        @Override
        public Optional<UUID> buscarIdPorDocumento(String documento) {
            return documentos.entrySet().stream()
                    .filter(entrada -> entrada.getValue().equals(documento))
                    .map(Map.Entry::getKey)
                    .findFirst();
        }

        @Override
        public Optional<VeiculoCadastrado> buscarPorId(UUID veiculoId) {
            return Optional.ofNullable(veiculos.get(veiculoId));
        }

        @Override
        public Optional<VeiculoCadastrado> buscarPorPlaca(String placa) {
            return Optional.ofNullable(placas.get(placa)).map(veiculos::get);
        }
    }

    private final OrdemServicoRepositoryEmMemoria repository = new OrdemServicoRepositoryEmMemoria();
    private final CadastroEmMemoria cadastro = new CadastroEmMemoria();
    private final List<Object> eventos = new ArrayList<>();
    private final PublicadorEventos publicador = eventos::add;
    private final ServicoRepository servicoRepository = mock(ServicoRepository.class);
    private final ReservaDePecas reservaDePecas = mock(ReservaDePecas.class);
    private final CriarOrdemServicoUseCase useCase =
            new CriarOrdemServicoUseCase(cadastro, cadastro, repository, publicador, servicoRepository, reservaDePecas);
    private final UUID clienteId = cadastro.cliente("52998224725");
    private final UUID veiculoId = cadastro.veiculo(clienteId, "ABC1D23");

    private static final String RELATO = "Barulho na suspensão dianteira";

    @Test
    void guardaServicosEPecasSolicitadosSemReservarEstoque() {
        UUID servicoId = UUID.randomUUID();
        UUID pecaId = UUID.randomUUID();
        when(servicoRepository.existePorId(servicoId)).thenReturn(true);
        when(reservaDePecas.existe(pecaId)).thenReturn(true);

        CriarOrdemServicoOutput output = useCase.execute(new CriarOrdemServicoInput(
                clienteId, null, veiculoId, null, RELATO,
                List.of(new ItemServicoInput(servicoId), new ItemServicoInput(servicoId)),
                List.of(new PecaSolicitadaInput(pecaId, 2))));

        OrdemServico salva = repository.buscarPorId(output.ordemServicoId()).orElseThrow();
        assertThat(salva.getServicosSolicitados()).containsExactly(servicoId);
        assertThat(salva.getPecasSolicitadas()).containsExactly(new ItemPecaSolicitada(pecaId, 2));
        verify(reservaDePecas, never()).reservar(any(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void rejeitaServicoOuPecaInexistenteNaAbertura() {
        assertThatThrownBy(() -> useCase.execute(new CriarOrdemServicoInput(
                clienteId, null, veiculoId, null, RELATO,
                List.of(new ItemServicoInput(UUID.randomUUID())), null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> useCase.execute(new CriarOrdemServicoInput(
                clienteId, null, veiculoId, null, RELATO,
                null, List.of(new PecaSolicitadaInput(UUID.randomUUID(), 1)))))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(eventos).isEmpty();
    }

    @Test
    void criaOrdemRecebidaParaClienteEVeiculoExistentes() {
        CriarOrdemServicoOutput output = useCase.execute(new CriarOrdemServicoInput(clienteId, veiculoId, RELATO));

        OrdemServico salva = repository.buscarPorId(output.ordemServicoId()).orElseThrow();
        assertThat(salva.getClienteId()).isEqualTo(clienteId);
        assertThat(salva.getVeiculoId()).isEqualTo(veiculoId);
        assertThat(salva.getStatus()).isEqualTo(StatusOrdemServico.RECEBIDA);
        assertThat(eventos).containsExactly(new OrdemServicoCriada(salva.getId(), salva.getCodigoAcesso()));
    }

    @Test
    void identificaClientePeloDocumentoEVeiculoPelaPlacaIgnorandoPontuacao() {
        CriarOrdemServicoOutput output = useCase.execute(
                new CriarOrdemServicoInput(null, "529.982.247-25", null, "abc-1d23", RELATO));

        OrdemServico salva = repository.buscarPorId(output.ordemServicoId()).orElseThrow();
        assertThat(salva.getClienteId()).isEqualTo(clienteId);
        assertThat(salva.getVeiculoId()).isEqualTo(veiculoId);        assertThat(eventos).containsExactly(new OrdemServicoCriada(salva.getId(), salva.getCodigoAcesso()));
    }

    @Test
    void clienteInexistenteViraRecursoNaoEncontrado() {
        assertThatThrownBy(() -> useCase.execute(new CriarOrdemServicoInput(UUID.randomUUID(), veiculoId, RELATO)))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Cliente não encontrado.");
        assertThat(repository.ordens).isEmpty();
    }

    @Test
    void documentoSemClienteViraRecursoNaoEncontrado() {
        assertThatThrownBy(() -> useCase.execute(
                new CriarOrdemServicoInput(null, "111.444.777-35", veiculoId, null, RELATO)))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Cliente não encontrado para o CPF/CNPJ informado.");
        assertThat(repository.ordens).isEmpty();
    }

    @Test
    void veiculoInexistenteViraRecursoNaoEncontrado() {
        assertThatThrownBy(() -> useCase.execute(new CriarOrdemServicoInput(clienteId, UUID.randomUUID(), RELATO)))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Veículo não encontrado.");
        assertThat(repository.ordens).isEmpty();
    }

    @Test
    void placaSemVeiculoViraRecursoNaoEncontrado() {
        assertThatThrownBy(() -> useCase.execute(new CriarOrdemServicoInput(clienteId, null, null, "XYZ9876", RELATO)))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Veículo não encontrado para a placa informada.");
        assertThat(repository.ordens).isEmpty();
    }

    @Test
    void veiculoDeOutroClienteViolaRegraDeNegocio() {
        UUID outroCliente = cadastro.cliente("11144477735");

        assertThatThrownBy(() -> useCase.execute(new CriarOrdemServicoInput(outroCliente, veiculoId, RELATO)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O veículo informado não pertence ao cliente.");
        assertThat(repository.ordens).isEmpty();
    }
}
