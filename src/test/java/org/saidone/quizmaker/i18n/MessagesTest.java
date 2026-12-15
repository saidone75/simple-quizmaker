package org.saidone.quizmaker.i18n;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

    @ParameterizedTest
    @ValueSource(strings = {"en", "la", "el", "ar"})
    void catalogsHaveTheSameKeysAndInterpolationArguments(String language) throws Exception {
        val italian = catalog("messages.properties");
        val translated = catalog("messages_" + language + ".properties");
        assertThat(translated.stringPropertyNames()).containsExactlyInAnyOrderElementsOf(italian.stringPropertyNames());
        val arguments = Pattern.compile("\\{\\d+}|%(?:\\d+\\$)?(?:\\.\\d+)?[sdn%]");
        for (val key : italian.stringPropertyNames()) {
            assertThat(translated.getProperty(key)).as(key).isNotBlank();
            val expected = arguments.matcher(italian.getProperty(key)).results().map(match -> match.group()).collect(Collectors.toList());
            val actual = arguments.matcher(translated.getProperty(key)).results().map(match -> match.group()).collect(Collectors.toList());
            assertThat(actual).as(key).containsExactlyInAnyOrderElementsOf(expected);
        }
    }

    @Test
    void defaultsToItalianAndFormatsBackendMessagesInEnglish() {
        assertThat(Messages.text("backend.quiz.notFound")).isEqualTo("Quiz non trovato");
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        assertThat(Messages.text("backend.student.id.notFound", "student-id")).isEqualTo("Student not found: student-id");
        assertThat(Messages.clientMessages()).containsEntry("js.question.progress", "Question {0} of {1}");
        assertThat(Messages.clientMessages().keySet()).noneMatch(key -> key.startsWith("backend."));
        LocaleContextHolder.setLocale(Locale.GERMAN);
        assertThat(Messages.text("backend.quiz.notFound")).isEqualTo("Quiz non trovato");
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
