package com.example.agent.architecture

import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.junit.AnalyzeClasses
import com.tngtech.archunit.junit.ArchTest
import com.tngtech.archunit.junit.ArchUnitRunner
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition
import org.junit.runner.RunWith

@RunWith(ArchUnitRunner::class)
@AnalyzeClasses(
    packages = ["com.example.agent"],
    importOptions = [ImportOption.DoNotIncludeTests::class],
)
class ArchUnitArchitectureTest {
    @ArchTest
    val domainDoesNotDependOnAndroid: ArchRule =
        noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("android..", "androidx..")

    @ArchTest
    val applicationDoesNotDependOnAdaptersOrFeatures: ArchRule =
        noClasses()
            .that()
            .resideInAPackage("..application..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..adapter..", "..feature..", "..app..")

    @ArchTest
    val packagesAreFreeOfCycles: ArchRule =
        SlicesRuleDefinition
            .slices()
            .matching("com.example.agent.(*)..")
            .should()
            .beFreeOfCycles()
            .allowEmptyShould(true)
}
