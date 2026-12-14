package br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.usecase;

import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RecursoNaoEncontradoException;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto.OrdemServicoStatusOutput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.usecase.VerificadorAcessoCliente;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServicoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ConsultarStatusOrdemServicoUseCase {

    private final OrdemServicoRepository repository;

    private final VerificadorAcessoCliente verificadorAcesso;

    public ConsultarStatusOrdemServicoUseCase(OrdemServicoRepository repository,
                                              VerificadorAcessoCliente verificadorAcesso) {
        this.repository = repository;
        this.verificadorAcesso = verificadorAcesso;
    }

    @Transactional(readOnly = true)
    public OrdemServicoStatusOutput execute(UUID ordemServicoId, String cpf, String codigoAcesso) {
        verificadorAcesso.validar(ordemServicoId, cpf, codigoAcesso);

        return repository.buscarPorId(ordemServicoId)
                .map(OrdemServicoStatusOutput::de)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Ordem de Serviço não encontrada."));
    }
}
