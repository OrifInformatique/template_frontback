package ch.sectioninformatique.template;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;

/**
 * Guards the separation between the template and the application.
 *
 * <p>The {@code template} package holds the code shared by every application
 * forked from this template, which must never be modified in an application;
 * the {@code app} package holds what each application adapts. The template
 * therefore never depends on the application: it reads what it needs from it
 * through interfaces (e.g. {@code RoleDefinitions}). Main and test classes are
 * both checked.
 */
class TemplateArchitectureTest {

    /** Root package of the project, e.g. {@code ch.sectioninformatique.template}. */
    private static final String ROOT = AuthApplication.class.getPackageName();

    private static final JavaClasses CLASSES = new ClassFileImporter().importPackages(ROOT);

    @Test
    void templateDoesNotDependOnApp() {
        noClasses().that().resideInAPackage(ROOT + ".template..")
                .should().dependOnClassesThat().resideInAPackage(ROOT + ".app..")
                .because("the template is shared by every application and must not know any of them")
                .check(CLASSES);
    }
}
