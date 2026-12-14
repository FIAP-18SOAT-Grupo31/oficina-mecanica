package br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.usecase;

import br.com.fiap.oficina_mecanica.compartilhado.application.PublicadorEventos;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RecursoNaoEncontradoException;
import br.com.fiap.oficina_mecanica.ordemservico.domain.evento.OrdemServicoEmDiagnostico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServicoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class IniciarDiagnosticoOrdemServicoUseCase {

    private final OrdemServicoRepository repository;
    private final PublicadorEventos publicador;

    public IniciarDiagnosticoOrdemServicoUseCase(OrdemServicoRepository repository, PublicadorEventos publicador) {
        this.repository = repository;
        this.publicador = publicador;
    }

    @Transactional
    public void execute(UUID ordemServicoId) {
        OrdemServico ordemServico = repository.buscarPorId(ordemServicoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Ordem de Serviço não encontrada."));

        ordemServico.iniciarDiagnostico();

        repository.salvar(ordemServico);
        publicador.publicar(new OrdemServicoEmDiagnostico(ordemServico.getId()));
    }
}
