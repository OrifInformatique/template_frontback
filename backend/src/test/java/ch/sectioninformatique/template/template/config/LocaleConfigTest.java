package ch.sectioninformatique.template.template.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;

/**
 * Unit tests for the message source built by {@link LocaleConfig}: discovery
 * of the bundles under {@code messages/} and precedence of the application's
 * bundles over the template's ones. Uses the test-only bundles
 * {@code messages/{template,app}/localeconfigtest/}.
 */
class LocaleConfigTest {

    private final MessageSource messageSource = new LocaleConfig().messageSource();

    /** The application's bundles are looked up before the template's ones. */
    @Test
    void appBundlesComeFirst() {
        List<String> basenames = List.copyOf(
                ((ReloadableResourceBundleMessageSource) messageSource).getBasenameSet());

        int lastApp = -1;
        int firstTemplate = Integer.MAX_VALUE;
        for (int i = 0; i < basenames.size(); i++) {
            if (basenames.get(i).startsWith("classpath:messages/app/")) {
                lastApp = i;
            } else if (basenames.get(i).startsWith("classpath:messages/template/")) {
                firstTemplate = Math.min(firstTemplate, i);
            }
        }
        assertTrue(basenames.contains("classpath:messages/template/common/messages"));
        assertTrue(basenames.contains("classpath:messages/app/messages"));
        assertTrue(lastApp < firstTemplate, "app bundles must precede template bundles: " + basenames);
    }

    /** A key defined by both the template and the application takes the application's value. */
    @Test
    void appMessageOverridesTemplateMessage() {
        assertEquals("from the application",
                messageSource.getMessage("localeconfigtest.overridden", null, Locale.ENGLISH));
    }

    /** A template key not redefined by the application keeps the template's value. */
    @Test
    void templateMessageIsResolved() {
        assertEquals("only in the template",
                messageSource.getMessage("localeconfigtest.templateOnly", null, Locale.ENGLISH));
        assertEquals("Unexpected error",
                messageSource.getMessage("error.unexpected", null, Locale.ENGLISH));
    }
}
