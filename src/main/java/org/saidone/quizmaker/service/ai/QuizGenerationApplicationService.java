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

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.saidone.quizmaker.i18n.Messages;
import org.saidone.quizmaker.dto.QuestionDto;
import org.saidone.quizmaker.entity.QuestionType;
import org.saidone.quizmaker.dto.QuizDto;
import org.saidone.quizmaker.dto.QuizGenerationRequestDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuizGenerationApplicationService {

    private final QuizGenerationService quizGenerationService;

    @Value("${app.ai.generation.max-questions:20}")
    private int maxQuestionsPerRequest;

    @Value("${app.ai.generation.max-attachment-chars:60000}")
    private int maxAttachmentChars;

    @Value("${app.ai.generation.max-attempts:2}")
    private int maxAttempts;

    public QuizDto.Request generateQuiz(QuizGenerationRequestDto request, String attachmentText) {
        validateRequestLimits(request);

        val safeAttachmentText = truncateAttachmentText(attachmentText);
        val attempts = Math.max(1, maxAttempts);

        RuntimeException lastError = null;
        for (int i = 1; i <= attempts; i++) {
            try {
                val generated = quizGenerationService.generateQuiz(request, safeAttachmentText);
                sanitize(generated, request);
                return generated;
            } catch (RuntimeException ex) {
                lastError = ex;
                log.warn("Tentativo generazione quiz {} di {} fallito", i, attempts, ex);
            }
        }
        throw new IllegalStateException(Messages.text("backend.impossibile.generare.il.quiz.con.l.ai.al"), lastError);
    }

    private void validateRequestLimits(QuizGenerationRequestDto request) {
        if (request == null || request.getNumberOfQuestions() == null || request.getNumberOfQuestions() < 1
                || request.getQuestionType() == null || request.getNumberOfOptions() == null
                || request.getNumberOfOptions() < 2 || request.getNumberOfOptions() > 4) {
            throw new IllegalStateException(Messages.text("backend.richiesta.di.generazione.non.valida"));
        }

        int effectiveMaxQuestions = Math.max(1, maxQuestionsPerRequest);
        if (request.getNumberOfQuestions() > effectiveMaxQuestions) {
            throw new IllegalStateException(String.format(Messages.text("backend.numero.massimo.domande.superato.limite.d"), effectiveMaxQuestions));
        }
    }

    private String truncateAttachmentText(String attachmentText) {
        if (!StringUtils.hasText(attachmentText)) {
            return null;
        }
        int effectiveMaxAttachmentChars = maxAttachmentChars > 0 ? maxAttachmentChars : 30000;
        return attachmentText.substring(0, Math.min(effectiveMaxAttachmentChars, attachmentText.length()));
    }

    private void sanitize(QuizDto.Request generated, QuizGenerationRequestDto request) {
        if (generated == null || generated.getQuestions() == null || generated.getQuestions().isEmpty()) {
            throw new IllegalStateException(Messages.text("backend.l.ia.non.ha.generato.domande.valide"));
        }
        if (!StringUtils.hasText(generated.getTitle())) {
            generated.setTitle("Quiz generato dall'IA");
        }
        if (!StringUtils.hasText(generated.getEmoji())) {
            generated.setEmoji("🤖");
        }

        generated.setQuestions(generated.getQuestions().stream()
                .filter(question -> hasValidQuestion(question, request))
                .limit(request.getNumberOfQuestions())
                .toList());

        if (generated.getQuestions().isEmpty()) {
            throw new IllegalStateException(Messages.text("backend.l.ia.non.ha.generato.domande.utilizzabili"));
        }
    }

    private boolean hasValidQuestion(QuestionDto question, QuizGenerationRequestDto request) {
        return question != null
                && StringUtils.hasText(question.getText())
                && StringUtils.hasText(question.getEmoji())
                && StringUtils.hasText(question.getFeedback())
                && question.hasValidAnswers()
                && question.getType() == request.getQuestionType()
                && question.getOptions().size() == (request.getQuestionType() == QuestionType.TRUE_FALSE
                    ? 2 : request.getNumberOfOptions());
    }

}
