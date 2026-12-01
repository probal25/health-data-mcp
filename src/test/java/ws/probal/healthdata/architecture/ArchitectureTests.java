package ws.probal.healthdata.architecture;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/** The package dependency rules of architecture section 3.6. */
class ArchitectureTests {

    private static final String DOMAIN = "ws.probal.healthdata.domain..";
    private static final String APPLICATION = "ws.probal.healthdata.application..";
    private static final String PERSISTENCE = "ws.probal.healthdata.persistence..";
    private static final String MCP = "ws.probal.healthdata.mcp..";
    private static final String LOADER = "ws.probal.healthdata.loader..";
    private static final String ACCESS = "ws.probal.healthdata.application.access..";
    private static final String SERVICE = "ws.probal.healthdata.application.service..";
    private static final String REPOSITORY = "ws.probal.healthdata.application.repository..";

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("ws.probal.healthdata");

    /** Guards against rules passing because nothing was imported. */
    @Test
    void applicationClassesAreExamined() {
        assertThat(CLASSES).extracting(javaClass -> javaClass.getSimpleName())
                .contains("Patient", "PatientAccess", "JdbcPatientRepository",
                        "SyntheticDataWriter", "HealthTool");
    }

    @Test
    void domainDependsOnlyOnItselfAndTheJdk() {
        classes().that().resideInAPackage(DOMAIN)
                .should().onlyDependOnClassesThat().resideInAnyPackage(DOMAIN, "java..")
                .check(CLASSES);
    }

    @Test
    void applicationDoesNotDependOnAdapters() {
        noClasses().that().resideInAPackage(APPLICATION)
                .should().dependOnClassesThat().resideInAnyPackage(PERSISTENCE, MCP)
                .check(CLASSES);
    }

    @Test
    void applicationDoesNotUseDatabaseApis() {
        noClasses().that().resideInAPackage(APPLICATION)
                .should().dependOnClassesThat()
                .resideInAnyPackage("java.sql..", "org.springframework.jdbc..")
                .check(CLASSES);
    }

    @Test
    void persistenceDoesNotDependOnMcp() {
        noClasses().that().resideInAPackage(PERSISTENCE)
                .should().dependOnClassesThat().resideInAPackage(MCP)
                .check(CLASSES);
    }

    @Test
    void mcpDoesNotReachIntoPersistence() {
        noClasses().that().resideInAPackage(MCP)
                .should().dependOnClassesThat().resideInAPackage(PERSISTENCE)
                .check(CLASSES);
    }

    @Test
    void mcpDoesNotUseDatabaseApis() {
        noClasses().that().resideInAPackage(MCP)
                .should().dependOnClassesThat()
                .resideInAnyPackage("java.sql..", "javax.sql..", "org.springframework.jdbc..")
                .check(CLASSES);
    }

    /** Storage needs only the interfaces it implements, never a use case. */
    @Test
    void persistenceUsesOnlyTheRepositoryInterfacesOfTheApplication() {
        noClasses().that().resideInAPackage(PERSISTENCE)
                .should().dependOnClassesThat(
                        resideInAPackage(APPLICATION).and(resideOutsideOfPackage(REPOSITORY)))
                .check(CLASSES);
    }

    @Test
    void accessControlDoesNotDependOnUseCases() {
        noClasses().that().resideInAPackage(ACCESS)
                .should().dependOnClassesThat().resideInAPackage(SERVICE)
                .check(CLASSES);
    }

    /** A tool that read a repository directly would skip the access check. */
    @Test
    void mcpCannotBypassTheServices() {
        noClasses().that().resideInAPackage(MCP)
                .should().dependOnClassesThat().resideInAPackage(REPOSITORY)
                .check(CLASSES);
    }

    /** Keeps the code that writes data out of the reach of the read-only application. */
    @Test
    void nothingDependsOnTheLoader() {
        noClasses().that().resideOutsideOfPackage(LOADER)
                .should().dependOnClassesThat().resideInAPackage(LOADER)
                .check(CLASSES);
    }

    @Test
    void loaderUsesOnlyTheDomainOfTheApplication() {
        noClasses().that().resideInAPackage(LOADER)
                .should().dependOnClassesThat().resideInAnyPackage(APPLICATION, PERSISTENCE, MCP)
                .check(CLASSES);
    }

    @Test
    void onlyTheLoaderWriterAndRunnerUseDatabaseApis() {
        noClasses().that().resideInAnyPackage("ws.probal.healthdata.loader.catalog..",
                        "ws.probal.healthdata.loader.model..",
                        "ws.probal.healthdata.loader.scenario..",
                        "ws.probal.healthdata.loader.generator..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("java.sql..", "javax.sql..", "org.springframework..")
                .check(CLASSES);
    }

    /** Who is signed in is a matter of the entry point; services see only a caller. */
    @Test
    void webAndSecurityTypesStayInTheMcpPackage() {
        noClasses().that().resideOutsideOfPackage(MCP)
                .should().dependOnClassesThat()
                .resideInAnyPackage("org.springframework.security..", "jakarta.servlet..",
                        "org.springframework.web..")
                .check(CLASSES);
    }

    @Test
    void mcpTypesStayInTheMcpPackage() {
        noClasses().that().resideOutsideOfPackage(MCP)
                .should().dependOnClassesThat()
                .resideInAnyPackage("org.springframework.ai..", "io.modelcontextprotocol..")
                .check(CLASSES);
    }
}
