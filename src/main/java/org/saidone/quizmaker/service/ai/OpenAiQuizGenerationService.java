/*
 * Alice's Simple Quiz Maker - fun quizzes for curious minds
 * Copyright (C) 2026 Miss Alice & Saidone
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.saidone.quizmaker.service.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.saidone.quizmaker.i18n.Messages;
import org.apache.logging.log4j.util.Strings;
import org.saidone.quizmaker.dto.QuestionDto;
import org.saidone.quizmaker.entity.QuestionType;
import org.saidone.quizmaker.dto.QuizDto;
import org.saidone.quizmaker.dto.QuizGenerationRequestDto;
import org.saidone.quizmaker.service.WikimediaImageSearchService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
@Slf4j
public class OpenAiQuizGenerationService implements QuizGenerationService {
    private static final int MAX_WIKIMEDIA_SEARCH_THREADS = 3;
    private static final int MAX_QUEUED_WIKIMEDIA_SEARCHES = 60;
    private final ThreadPoolExecutor wikimediaSearchExecutor = new ThreadPoolExecutor(
            MAX_WIKIMEDIA_SEARCH_THREADS, MAX_WIKIMEDIA_SEARCH_THREADS,
            0L, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(MAX_QUEUED_WIKIMEDIA_SEARCHES),
            new ThreadPoolExecutor.AbortPolicy());

    @Value("${app.ai.generation.image-search-timeout:5m}")
    private Duration imageSearchTimeout = Duration.ofMinutes(5);

    private final ObjectMapper objectMapper;
    private final RestClient openAiRestClient;
    private final WikimediaImageSearchService wikimediaImageSearchService;

    @Value("${app.openai.api-key:}")
    private String apiKey;

    @Value("${app.openai.model:gpt-5.4-mini}")
    private String model;

    private static final String QUIZ_JSON_SCHEMA_TEMPLATE = """
            {
              "type": "object",
              "additionalProperties": false,
              "required": ["title", "emoji", "questions"],
              "properties": {
                "title": { "type": "string" },
                "emoji": { "type": "string" },
                "questions": {
                  "type": "array",
                  "minItems": 1,
                  "items": {
                    "type": "object",
                    "additionalProperties": false,
                    "required": ["type", "text", "emoji", "imageKeywords", "imageUrl", "options", "answer", "feedback"],
                    "properties": {
                      "type": { "type": "string", "enum": ["%s"] },
                      "text": { "type": "string" },
                      "emoji": { "type": "string" },
                      "imageKeywords": { "type": "string" },
                      "imageUrl": { "type": "string" },
                      "options": {
                        "type": "array",
                        "minItems": %d,
                        "maxItems": %d,
                        "items": { "type": "string" }
                      },
                      "answer": { "type": "integer", "minimum": 0, "maximum": %d },
                      "feedback": { "type": "string" }
                    }
                  }
                }
              }
            }
            """;

    @PostConstruct
    void initSchema() {
        try {
            objectMapper.readTree(QUIZ_JSON_SCHEMA_TEMPLATE.formatted("MULTIPLE_CHOICE", 4, 4, 3));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(Messages.text("backend.ai.schema.invalid"), e);
        }
    }

    @Override
    public QuizDto.Request generateQuiz(QuizGenerationRequestDto request, String attachmentText) {
        if (!StringUtils.hasText(apiKey)) {
            throw new IllegalStateException(Messages.text("backend.ai.key.configure"));
        }

        val payload = buildPayload(request, attachmentText);
        val responseBody = openAiRestClient.post()
                .uri("/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, String.format("Bearer %s", apiKey))
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(String.class);

        try {
            val root = objectMapper.readTree(responseBody);
            val rawJson = root.path("choices").path(0).path("message").path("content").asText();
            val generatedQuiz = objectMapper.readValue(rawJson, QuizDto.Request.class);
            checkGeneratedImageUrls(
                    generatedQuiz,
                    Boolean.TRUE.equals(request.getIncludeAiImages()),
                    request.getImageSearchMode()
            );
            randomizeAnswerPositions(generatedQuiz);
            return generatedQuiz;
        } catch (Exception e) {
            log.error("Risposta OpenAI non valida: {}", responseBody, e);
            throw new IllegalStateException(Messages.text("backend.ai.response.invalid"));
        }
    }

    void checkGeneratedImageUrls(QuizDto.Request quiz, boolean includeAiImages, String imageSearchMode) {
        if (quiz == null || quiz.getQuestions() == null) {
            return;
        }
        val questions = quiz.getQuestions();
        // Only this request thread updates the DTO. Cancelled HTTP/native work
        // may finish late, but must never modify an already returned quiz.
        for (val question : questions) {
            if (question == null) continue;
            question.setImageUrl(Strings.EMPTY);
            if (!includeAiImages) question.setImageKeywords(Strings.EMPTY);
        }
        if (!includeAiImages) return;

        val deadline = System.nanoTime() + imageSearchTimeout.toNanos();
        val tasks = submitImageSearches(questions, imageSearchMode);
        resolveImageSearches(tasks, deadline);
    }

    private List<PendingImage> submitImageSearches(List<QuestionDto> questions, String imageSearchMode) {
        val tasks = new ArrayList<PendingImage>();
        try {
            for (val question : questions) {
                if (question == null || !StringUtils.hasText(question.getImageKeywords())) continue;
                val keywords = parseImageKeywords(question.getImageKeywords());
                if (keywords.length == 0) continue;
                question.setImageKeywords(String.join(", ", keywords));
                val task = wikimediaSearchExecutor.submit(
                        () -> wikimediaImageSearchService.searchImage(keywords, imageSearchMode));
                tasks.add(new PendingImage(question, task));
            }
        } catch (RejectedExecutionException _) {
            // Keep accepted work; remaining questions simply have no image.
            log.warn("Coda ricerche Wikimedia satura: alcune immagini saranno omesse.");
        }
        return tasks;
    }

    private void resolveImageSearches(List<PendingImage> tasks, long deadline) {
        try {
            for (val pending : tasks) {
                val remaining = deadline - System.nanoTime();
                if (remaining <= 0) throw new TimeoutException();
                val imageUrl = pending.task().get(remaining, TimeUnit.NANOSECONDS);
                pending.question().setImageUrl(StringUtils.hasText(imageUrl) ? imageUrl : Strings.EMPTY);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Risoluzione immagini Wikimedia interrotta: {}", e.getMessage());
        } catch (TimeoutException _) {
            log.warn("Tempo massimo per la risoluzione immagini Wikimedia superato.");
        } catch (ExecutionException | CancellationException e) {
            log.warn("Errore durante la risoluzione immagini Wikimedia: {}", e.getMessage());
        } finally {
            tasks.forEach(pending -> pending.task().cancel(true));
            wikimediaSearchExecutor.purge();
        }
    }

    private record PendingImage(QuestionDto question, Future<String> task) {}

    @PreDestroy
    void shutdownWikimediaSearchExecutor() {
        wikimediaSearchExecutor.shutdownNow().forEach(task -> {
            if (task instanceof Future<?> future) future.cancel(true);
        });
    }

    private String[] parseImageKeywords(String imageKeywords) {
        if (!StringUtils.hasText(imageKeywords)) {
            return new String[0];
        }

        return Arrays.stream(imageKeywords.split("[,;\\n]+"))
                .map(String::trim)
                .map(s -> s.replaceFirst("^\\d+[\\)\\.\\-:]\\s*", ""))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .distinct()
                .toArray(String[]::new);
    }

    void randomizeAnswerPositions(QuizDto.Request quiz) {
        randomizeAnswerPositions(quiz, ThreadLocalRandom.current());
    }

    void randomizeAnswerPositions(QuizDto.Request quiz, Random random) {
        if (quiz == null || quiz.getQuestions() == null) {
            return;
        }

        for (val question : quiz.getQuestions()) {
            if (question == null || question.getType() == QuestionType.TRUE_FALSE
                    || question.getOptions() == null || question.getOptions().size() < 2 || question.getOptions().size() > 4) {
                continue;
            }
            if (question.getAnswer() == null || question.getAnswer() < 0 || question.getAnswer() >= question.getOptions().size()) {
                continue;
            }

            val options = question.getOptions();
            val correctOption = options.get(question.getAnswer());

            Collections.shuffle(options, random);
            question.setAnswer(options.indexOf(correctOption));
        }
    }

    Map<String, Object> buildPayload(QuizGenerationRequestDto request, String attachmentText) {
        int numberOfOptions = request.getQuestionType() == QuestionType.TRUE_FALSE ? 2 : request.getNumberOfOptions();
        val formatInstruction = request.getQuestionType() == QuestionType.TRUE_FALSE
                ? "Ogni domanda deve essere un'affermazione da valutare. options deve essere esattamente [\"Vero\", \"Falso\"], in questo ordine. Usa answer 0 per vero e 1 per falso. Alterna affermazioni vere e false."
                : String.format("Ogni domanda deve avere esattamente %d risposte a scelta multipla.", numberOfOptions);
        val userPrompt = """
                Crea un quiz in italiano e rispondi SOLO con JSON valido compatibile con QuizDto.Request.
                Campi obbligatori: title (string), emoji (string), questions (array).
                Ogni question deve avere: type, text, emoji, imageKeywords, imageUrl, options, answer (indice della risposta corretta), feedback.
                type deve essere %s.
                %s
                imageKeywords deve contenere 2-6 keyword in inglese, separate da virgola, in ordine di importanza (la più importante per prima), pensate per cercare immagini su Wikimedia Commons.
                imageUrl deve essere sempre stringa vuota: verrà valorizzato dal backend.
                
                Vincoli:
                - Argomento: %s
                - Numero domande: %d
                - Difficoltà: %s
                - Tono: %s
                - Evita domande duplicate.
                - Le risposte devono essere chiare e plausibili.
                - answer deve sempre puntare a un indice valido
                - feedback deve contenere una curiosità sulla risposta corretta
                - %s
                
                Testo di riferimento allegato (se presente):
                %s
                """.formatted(
                request.getQuestionType().name(),
                formatInstruction,
                request.getTopic(),
                request.getNumberOfQuestions(),
                request.getDifficulty(),
                request.getTone(),
                Boolean.TRUE.equals(request.getIncludeAiImages())
                        ? "Per ogni domanda imposta imageKeywords in inglese, evitando URL e frasi lunghe. Imposta sempre imageUrl a stringa vuota."
                        : "Imposta imageKeywords sempre come stringa vuota e imageUrl sempre come stringa vuota.",
                StringUtils.hasText(attachmentText) ? attachmentText : "N/A"
        );

        val payload = new HashMap<String, Object>();
        payload.put("model", model);
        payload.put("response_format", responseFormat(request));
        payload.put("messages", List.of(
                Map.of("role", "system", "content", "Sei un assistente che crea quiz didattici accurati in italiano."),
                Map.of("role", "user", "content", userPrompt)
        ));
        return payload;
    }

    private Map<String, Object> responseFormat(QuizGenerationRequestDto request) {
        return Map.of(
                "type", "json_schema",
                "json_schema", Map.of(
                        "name", "quiz_dto_request",
                        "strict", true,
                        "schema", parseQuizSchema(request)
                )
        );
    }

    private Map<String, Object> parseQuizSchema(QuizGenerationRequestDto request) {
        val numberOfOptions = request.getQuestionType() == QuestionType.TRUE_FALSE ? 2 : request.getNumberOfOptions();
        try {
            val schema = objectMapper.readValue(QUIZ_JSON_SCHEMA_TEMPLATE.formatted(
                    request.getQuestionType().name(), numberOfOptions, numberOfOptions, numberOfOptions - 1), new TypeReference<Map<String, Object>>() {
            });
            if (!"object".equals(schema.get("type"))) {
                throw new IllegalStateException(Messages.text("backend.ai.schema.type.invalid"));
            }
            return schema;
        } catch (Exception e) {
            throw new IllegalStateException(Messages.text("backend.ai.schema.invalid"), e);
        }
    }
}
