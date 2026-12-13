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

package org.saidone.quizmaker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.UtilityClass;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@UtilityClass
public class QuizDto {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Request {
        @NotBlank(message = "{backend.il.titolo.e.obbligatorio}")
        private String title;

        @NotBlank(message = "{backend.l.emoji.e.obbligatoria}")
        private String emoji;

        @NotNull(message = "{backend.le.domande.sono.obbligatorie}")
        private List<QuestionDto> questions;

        @Valid
        @Size(max = 8, message = "{backend.puoi.impostare.al.massimo.8.badge.per.quiz}")
        private List<@NotNull QuizBadgeDefinition> badges;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Response {
        private Integer version;
        private UUID id;
        private String title;
        private String emoji;
        private List<QuestionDto> questions;
        private Integer questionsCount;
        private List<QuizBadgeDefinition> badges;
        private LocalDateTime createdAt;
        private String createdByUsername;
        private LocalDateTime modifiedAt;
        private String modifiedByUsername;
        private Boolean published;
        private Boolean publicAccess;
        private Boolean archived;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PublicationUpdateRequest {
        @NotNull(message = "{backend.il.campo.published.e.obbligatorio}")
        private Boolean published;
    }

    public record PublicQuiz(UUID id, String title, String emoji, List<QuestionDto> questions) {}

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PublicAccessUpdateRequest {
        @NotNull(message = "{backend.il.campo.enabled.e.obbligatorio}")
        private Boolean enabled;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ShareRequest {
        @NotNull(message = "{backend.la.lista.insegnanti.e.obbligatoria}")
        @Size(min = 1, message = "{backend.seleziona.almeno.un.insegnante}")
        private List<UUID> teacherIds;
    }

}
