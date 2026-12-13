package org.saidone.quizmaker.i18n;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class MessagesTest {
    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void catalogsHaveTheSameKeysAndInterpolationArguments() throws Exception {
        val italian = catalog("messages.properties");
        val english = catalog("messages_en.properties");
        assertThat(english.stringPropertyNames()).containsExactlyInAnyOrderElementsOf(italian.stringPropertyNames());
        val arguments = Pattern.compile("\\{\\d+}|%(?:\\d+\\$)?[sd]");
        for (val key : italian.stringPropertyNames()) {
            assertThat(english.getProperty(key)).as(key).isNotBlank();
            val expected = arguments.matcher(italian.getProperty(key)).results().map(match -> match.group()).collect(Collectors.toList());
            val actual = arguments.matcher(english.getProperty(key)).results().map(match -> match.group()).collect(Collectors.toList());
            assertThat(actual).as(key).containsExactlyInAnyOrderElementsOf(expected);
        }
    }

    @Test
    void defaultsToItalianAndFormatsBackendMessagesInEnglish() {
        assertThat(Messages.text("backend.quiz.non.trovato")).isEqualTo("Quiz non trovato");
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        assertThat(Messages.text("backend.studente.non.trovato.s", "student-id")).isEqualTo("Student not found: student-id");
        assertThat(Messages.clientMessages()).containsEntry("js.domanda.0.di.1", "Question {0} of {1}");
        assertThat(Messages.clientMessages().keySet()).noneMatch(key -> key.startsWith("backend."));
        LocaleContextHolder.setLocale(Locale.GERMAN);
        assertThat(Messages.text("backend.quiz.non.trovato")).isEqualTo("Quiz non trovato");
    }

    private Properties catalog(String name) throws Exception {
        val properties = new Properties();
        try (val stream = getClass().getClassLoader().getResourceAsStream(name);
             val reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }
}
