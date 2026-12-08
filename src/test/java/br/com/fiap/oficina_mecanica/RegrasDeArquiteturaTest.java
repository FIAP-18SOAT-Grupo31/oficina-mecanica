package br.com.fiap.oficina_mecanica;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

@AnalyzeClasses(packages = "br.com.fiap.oficina_mecanica", importOptions = ImportOption.DoNotIncludeTests.class)
class RegrasDeArquiteturaTest {

    private static final String DOMINIO = "Domínio";
    private static final String APLICACAO = "Aplicação";
    private static final String INFRAESTRUTURA = "Infraestrutura";

    @ArchTest
    static final ArchRule camadasDeCadaModulo = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer(DOMINIO).definedBy("..domain..")
            .layer(APLICACAO).definedBy("..application..")
            .layer(INFRAESTRUTURA).definedBy("..infrastructure..")
            .whereLayer(INFRAESTRUTURA).mayNotBeAccessedByAnyLayer()
            .whereLayer(APLICACAO).mayOnlyBeAccessedByLayers(INFRAESTRUTURA)
            .whereLayer(DOMINIO).mayOnlyBeAccessedByLayers(APLICACAO, INFRAESTRUTURA)
            .because("o domínio não conhece casos de uso nem adapters, e a aplicação não conhece a infraestrutura");

    @ArchTest
    static final ArchRule dominioSemFramework = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta.persistence..", "jakarta.transaction..", "org.hibernate..")
            .because("as regras de negócio não dependem de Spring nem de JPA");

    @ArchTest
    static final ArchRule ordemServicoNaoAcessaOEstoque = noClasses()
            .that().resideInAPackage("..oficina_mecanica.ordemservico..")
            .should().dependOnClassesThat().resideInAPackage("..oficina_mecanica.estoque..")
            .because("a ordem de serviço movimenta peças só pela porta ReservaDePecas, implementada no módulo estoque");

    @ArchTest
    static final ArchRule casosDeUsoNaAplicacao = classes()
            .that().areAnnotatedWith(Service.class)
            .should().resideInAPackage("..application..")
            .because("os casos de uso ficam na camada de aplicação");

    @ArchTest
    static final ArchRule controllersNaInfraestrutura = classes()
            .that().areAnnotatedWith(RestController.class)
            .should().resideInAPackage("..infrastructure..")
            .because("controllers são adapters de entrada");

    @ArchTest
    static final ArchRule entidadesJpaNaInfraestrutura = classes()
            .that().areAnnotatedWith(Entity.class)
            .should().resideInAPackage("..infrastructure..")
            .because("o mapeamento JPA é detalhe de persistência");
}
