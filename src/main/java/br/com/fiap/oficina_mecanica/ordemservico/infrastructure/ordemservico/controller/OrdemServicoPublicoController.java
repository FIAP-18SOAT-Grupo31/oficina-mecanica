package br.com.fiap.oficina_mecanica.ordemservico.infrastructure.ordemservico.controller;

import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto.AcessoClienteInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto.OrdemServicoClienteOutput;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto.OrdemServicoStatusOutput;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.usecase.ConsultarOrdemServicoClienteUseCase;
import br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.usecase.ConsultarStatusOrdemServicoUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/publico/ordens-servico")
@Tag(name = "Ordens de Serviço - Cliente")
@SecurityRequirements
public class OrdemServicoPublicoController {

    private final ConsultarOrdemServicoClienteUseCase consultarOrdemServicoClienteUseCase;

    private final ConsultarStatusOrdemServicoUseCase consultarStatusOrdemServicoUseCase;

    public OrdemServicoPublicoController(ConsultarOrdemServicoClienteUseCase consultarOrdemServicoClienteUseCase,
                                         ConsultarStatusOrdemServicoUseCase consultarStatusOrdemServicoUseCase) {
        this.consultarOrdemServicoClienteUseCase = consultarOrdemServicoClienteUseCase;
        this.consultarStatusOrdemServicoUseCase = consultarStatusOrdemServicoUseCase;
    }

    @PostMapping("/{id}/status")
    @Operation(summary = "Consulta apenas o status da ordem de serviço, com uma descrição amigável, usando CPF e código de acesso")
    public ResponseEntity<OrdemServicoStatusOutput> status(@PathVariable UUID id,
                                                           @Valid @RequestBody AcessoClienteInput input) {
        return ResponseEntity.ok(consultarStatusOrdemServicoUseCase.execute(id, input.cpf(), input.codigoAcesso()));
    }

    // POST mantém CPF e código de acesso fora da URL e dos logs de acesso.
    @PostMapping("/{id}/consultar")
    @Operation(summary = "Consulta o andamento da ordem de serviço com CPF e código de acesso")
    public ResponseEntity<OrdemServicoClienteOutput> consultar(@PathVariable UUID id,
                                                               @Valid @RequestBody AcessoClienteInput input) {
        return ResponseEntity.ok(consultarOrdemServicoClienteUseCase.execute(id, input.cpf(), input.codigoAcesso()));
    }
}
