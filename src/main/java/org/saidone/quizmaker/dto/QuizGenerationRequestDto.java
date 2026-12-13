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

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import org.saidone.quizmaker.entity.QuestionType;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class QuizGenerationRequestDto {

    @NotBlank(message = "{backend.l.argomento.e.obbligatorio}")
    private String topic;

    @Min(value = 1, message = "{backend.il.numero.di.domande.deve.essere.almeno.1}")
    private Integer numberOfQuestions;

    @NotBlank(message = "{backend.la.difficolta.e.obbligatoria}")
    private String difficulty;

    @NotBlank(message = "{backend.il.tono.e.obbligatorio}")
    private String tone;

    @NotNull(message = "{backend.il.tipo.di.domanda.e.obbligatorio}")
    private QuestionType questionType = QuestionType.MULTIPLE_CHOICE;

    @NotNull(message = "{backend.il.numero.di.risposte.e.obbligatorio}")
    @Min(value = 2, message = "{backend.sono.necessarie.almeno.2.risposte}")
    @Max(value = 4, message = "{backend.puoi.impostare.al.massimo.4.risposte}")
    private Integer numberOfOptions = 4;

    private Boolean includeAiImages = false;

    private String imageSearchMode;
}
