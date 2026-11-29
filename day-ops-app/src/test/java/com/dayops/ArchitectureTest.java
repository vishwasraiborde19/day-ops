package com.dayops;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * The layers: controller (+ security) -> service -> dao and ai -> model. Maven stops a lower module from depending on a
 * higher one; these rules stop wrong access inside the shared runtime and keep the packages honest.
 */
@AnalyzeClasses(packages = "com.dayops", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    /** No cycles between layers. */
    @ArchTest
    static final ArchRule noCyclesBetweenLayers = slices().matching("com.dayops.(*)..")
            .should().beFreeOfCycles();

    /** The model is plain data: events, exceptions and domain types. No other layer, no Spring. */
    @ArchTest
    static final ArchRule modelIsPlainData = noClasses().that().resideInAPackage("com.dayops.model..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.dayops.dao..", "com.dayops.ai..", "com.dayops.service..", "com.dayops.controller..",
                    "com.dayops.security..", "com.dayops.config..", "org.springframework..");

    /** The AI agent is a separate module that knows the model only: it can be swapped or split out on its own. */
    @ArchTest
    static final ArchRule aiKnowsOnlyTheModel = noClasses().that().resideInAPackage("com.dayops.ai..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.dayops.dao..", "com.dayops.service..", "com.dayops.controller..", "com.dayops.security..",
                    "com.dayops.config..");

    /** Only services use the AI agent: controllers and security never call it directly. */
    @ArchTest
    static final ArchRule onlyServicesUseTheAiAgent = noClasses()
            .that().resideInAnyPackage("com.dayops.controller..", "com.dayops.security..")
            .should().dependOnClassesThat().resideInAPackage("com.dayops.ai..");

    /** The DAO knows the model only. */
    @ArchTest
    static final ArchRule daoKnowsOnlyTheModel = noClasses().that().resideInAPackage("com.dayops.dao..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.dayops.service..", "com.dayops.controller..", "com.dayops.security..", "com.dayops.config..");

    /** Only services use the DAO: controllers, security and config go through a service. */
    @ArchTest
    static final ArchRule onlyServicesUseTheDao = noClasses()
            .that().resideInAnyPackage("com.dayops.controller..", "com.dayops.security..")
            .should().dependOnClassesThat().resideInAPackage("com.dayops.dao..");

    /** Callers depend on the Repository interface, never on a storage implementation, so storage can be swapped. */
    @ArchTest
    static final ArchRule nobodyDependsOnAStorageImplementation = noClasses()
            .that().resideOutsideOfPackage("com.dayops.dao.inmemory..")
            .should().dependOnClassesThat().resideInAPackage("com.dayops.dao.inmemory..");

    /** Services know nothing about HTTP or the application that wires them. */
    @ArchTest
    static final ArchRule servicesDoNotKnowTheWebOrTheApp = noClasses().that().resideInAPackage("com.dayops.service..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.dayops.controller..", "com.dayops.security..", "com.dayops.config..");

    /** Service implementations are wired by Spring; nobody outside the service layer uses them directly. */
    @ArchTest
    static final ArchRule serviceImplementationsArePrivateToTheServiceLayer = classes()
            .that().resideInAPackage("com.dayops.service.impl..")
            .should().onlyHaveDependentClassesThat().resideInAPackage("com.dayops.service..");

    /** Layers below the app know nothing about the app. */
    @ArchTest
    static final ArchRule nothingDependsOnTheApplicationClass = noClasses()
            .that().resideOutsideOfPackages("com.dayops")
            .should().dependOnClassesThat().haveFullyQualifiedName("com.dayops.DayOpsApplication");
}
