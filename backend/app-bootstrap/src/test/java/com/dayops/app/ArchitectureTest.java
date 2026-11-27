package com.dayops.app;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Guards the module boundaries so they do not erode: Maven stops wrong dependencies between projects,
 * these rules stop wrong access inside the shared runtime.
 */
@AnalyzeClasses(packages = "com.dayops", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    /** Modules never reach into another module's internal package. */
    @ArchTest
    static final ArchRule internalsArePrivateToTheirModule = classes()
            .that().resideInAPackage("com.dayops.(*).internal..")
            .should(onlyBeUsedByTheirOwnModule());

    /** No cycles between modules. */
    @ArchTest
    static final ArchRule noCyclesBetweenModules = slices().matching("com.dayops.(*)..")
            .should().beFreeOfCycles();

    /** Feature modules know nothing about the application that wires them. */
    @ArchTest
    static final ArchRule modulesDoNotDependOnBootstrap = noClasses()
            .that().resideOutsideOfPackage("com.dayops.app..")
            .should().dependOnClassesThat().resideInAPackage("com.dayops.app..");

    /** The shared kernel depends on nothing else in the system. */
    @ArchTest
    static final ArchRule kernelIsAtTheBottom = noClasses()
            .that().resideInAPackage("com.dayops.kernel..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.dayops.model..", "com.dayops.identity..", "com.dayops.planning..", "com.dayops.social..",
                    "com.dayops.timeline..", "com.dayops.aiagent..",
                    "com.dayops.plancuration..", "com.dayops.runtimeplanner..", "com.dayops.persistence..",
                    "com.dayops.app..");

    /** The model is plain data: it depends on the kernel and the JDK only, never on a feature, persistence or the app. */
    @ArchTest
    static final ArchRule modelIsPlainData = noClasses()
            .that().resideInAPackage("com.dayops.model..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.dayops.identity..", "com.dayops.planning..", "com.dayops.social..", "com.dayops.timeline..",
                    "com.dayops.aiagent..", "com.dayops.plancuration..", "com.dayops.runtimeplanner..",
                    "com.dayops.persistence..", "com.dayops.app..", "org.springframework..");

    /** Features talk to each other through events or public interfaces, never to persistence. */
    @ArchTest
    static final ArchRule nobodyDependsOnPersistence = noClasses()
            .that().resideOutsideOfPackages("com.dayops.persistence..")
            .should().dependOnClassesThat().resideInAPackage("com.dayops.persistence..");

    private static ArchCondition<JavaClass> onlyBeUsedByTheirOwnModule() {
        return new ArchCondition<>("only be used from their own module") {
            @Override
            public void check(JavaClass internal, ConditionEvents events) {
                String module = internal.getPackageName().split("\\.")[2];
                internal.getDirectDependenciesToSelf().forEach(dependency -> {
                    String originPackage = dependency.getOriginClass().getPackageName();
                    boolean sameModule = originPackage.equals("com.dayops." + module)
                            || originPackage.startsWith("com.dayops." + module + ".");
                    if (!sameModule) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                });
            }
        };
    }
}
