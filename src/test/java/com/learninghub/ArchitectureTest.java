package com.learninghub;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** The layers: controller -> service -> dao -> model. Each layer may only use the ones to its right. */
@AnalyzeClasses(packages = "com.learninghub", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule controllersTalkToServicesNotToDao = noClasses().that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAnyPackage("..dao..")
            .because("controllers go through services");

    @ArchTest
    static final ArchRule controllersDoNotReturnEntities = noClasses().that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().haveFullyQualifiedName("com.learninghub.model.User")
            .orShould().dependOnClassesThat().haveFullyQualifiedName("com.learninghub.model.Topic")
            .because("the API speaks in DTOs, so entities (and password hashes) cannot leak");

    @ArchTest
    static final ArchRule servicesDoNotKnowControllers = noClasses().that().resideInAPackage("..service..")
            .should().dependOnClassesThat().resideInAPackage("..controller..");

    @ArchTest
    static final ArchRule daoIsOnlyUsedByServices = classes().that().resideInAPackage("..dao..")
            .should().onlyHaveDependentClassesThat().resideInAnyPackage("..service..", "..dao..");

    @ArchTest
    static final ArchRule daoKnowsOnlyTheModel = noClasses().that().resideInAPackage("..dao..")
            .should().dependOnClassesThat().resideInAnyPackage("..service..", "..controller..", "..security..");

    @ArchTest
    static final ArchRule modelIsPlainData = noClasses().that().resideInAPackage("..model..")
            .should().dependOnClassesThat().resideInAnyPackage("..controller..", "..service..", "..dao..", "..security..",
                    "org.springframework..")
            .because("model is entities and DTOs only");

    @ArchTest
    static final ArchRule topicsKnowUsersOnlyByIdFromTheToken = noClasses().that().haveSimpleNameStartingWith("Topic")
            .should().dependOnClassesThat().haveSimpleNameStartingWith("User")
            .because("the learning part never reads accounts; it only gets a user id from the token");
}
