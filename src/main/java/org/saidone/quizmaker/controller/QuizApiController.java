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

package org.saidone.quizmaker.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.saidone.quizmaker.i18n.Messages;
import org.saidone.quizmaker.dto.QuizDto;
import org.saidone.quizmaker.dto.QuizGenerationRequestDto;
import org.saidone.quizmaker.dto.QuestionImageUploadDto;
import org.saidone.quizmaker.dto.QuizSubmissionDto;
import org.saidone.quizmaker.dto.QuizBadgeDefinition;
import org.saidone.quizmaker.dto.QuizBadgeGenerationRequest;
import org.saidone.quizmaker.service.ai.OpenAiBadgeGenerationService;
import org.saidone.quizmaker.service.DocumentTextExtractorService;
import org.saidone.quizmaker.service.QuestionImageStorageService;
import org.saidone.quizmaker.service.WikipediaTextExtractorService;
import org.saidone.quizmaker.service.ai.QuizGenerationApplicationService;
import org.saidone.quizmaker.service.QuizService;
import org.saidone.quizmaker.service.QuizSharingService;
import org.saidone.quizmaker.service.QuizSubmissionService;
import org.saidone.quizmaker.service.TeacherAuthenticationService;
import org.saidone.quizmaker.service.StudentAuthenticationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/quizzes")
@RequiredArgsConstructor
public class QuizApiController {

    private final QuizService quizService;
    private final QuizSubmissionService quizSubmissionService;
    private final QuizGenerationApplicationService quizGenerationApplicationService;
    private final DocumentTextExtractorService documentTextExtractorService;
    private final QuestionImageStorageService questionImageStorageService;
    private final WikipediaTextExtractorService wikipediaTextExtractorService;
    private final TeacherAuthenticationService teacherAuthenticationService;
    private final StudentAuthenticationService studentAuthenticationService;
    private final QuizSharingService quizSharingService;
    private final OpenAiBadgeGenerationService badgeGenerationService;

    @PostMapping("/badges/generate")
    public ResponseEntity<List<QuizBadgeDefinition>> generateBadges(@Valid @RequestBody QuizBadgeGenerationRequest request) {
        return ResponseEntity.ok(badgeGenerationService.generate(request, teacherAuthenticationService.getCurrentTeacher()));
    }

    @GetMapping
    public ResponseEntity<List<QuizDto.Response>> getAll() {
        val student = studentAuthenticationService.getCurrentStudent();
        return ResponseEntity.ok(quizService.findPublishedForTeacher(student.getTeacher()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<QuizDto.Response> getById(@PathVariable UUID id) {
        val student = studentAuthenticationService.getCurrentStudent();
        return ResponseEntity.ok(quizService.findPublishedByIdForTeacher(id, student.getTeacher()));
    }

    @GetMapping("/{id}/review")
    public ResponseEntity<QuizSubmissionDto.Review> review(@PathVariable UUID id) {
        return ResponseEntity.ok(quizSubmissionService.review(id, studentAuthenticationService.getCurrentStudent()));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<QuizSubmissionDto.Response> submit(
            @PathVariable UUID id,
            @Valid @RequestBody QuizSubmissionDto.Request request) {
        val student = studentAuthenticationService.getCurrentStudent();
        return ResponseEntity.ok(quizSubmissionService.submit(id, student, request.getAnswers()));
    }

    @PostMapping("/{quizId}/unlock/{studentId}")
    public ResponseEntity<Void> unlockQuiz(
            @PathVariable UUID quizId,
            @PathVariable UUID studentId) {
        quizSubmissionService.unlockQuizForStudent(studentId, quizId, teacherAuthenticationService.getCurrentTeacher());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{quizId}/unlock-all")
    public ResponseEntity<Integer> unlockAllForQuiz(@PathVariable UUID quizId) {
        return ResponseEntity.ok(quizSubmissionService.unlockAllForQuiz(quizId, teacherAuthenticationService.getCurrentTeacher()));
    }

    @PostMapping
    public ResponseEntity<QuizDto.Response> create(@Valid @RequestBody QuizDto.Request request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(quizService.create(request, teacherAuthenticationService.getCurrentTeacher()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<QuizDto.Response> update(
            @PathVariable UUID id,
            @Valid @RequestBody QuizDto.Request request) {
        return ResponseEntity.ok(quizService.update(id, request, teacherAuthenticationService.getCurrentTeacher()));
    }

    @PostMapping(value = "/images", consumes = {"multipart/form-data"})
    public ResponseEntity<QuestionImageUploadDto> uploadQuestionImage(@RequestParam("file") MultipartFile file) {
        val teacher = teacherAuthenticationService.getCurrentTeacher();
        if (!teacher.isImageUploadEnabled()) {
            throw new IllegalStateException(Messages.text("backend.caricamento.immagini.disabilitato.nel.profilo.insegnante"));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(questionImageStorageService.store(file, teacher));
    }

    @GetMapping("/images/{imageId}")
    public ResponseEntity<Resource> getQuestionImage(@PathVariable UUID imageId) {
        val mediaType = questionImageStorageService.resolveMediaType(imageId);
        val resource = questionImageStorageService.load(imageId);
        return ResponseEntity.ok()
                .contentType(mediaType == null ? MediaType.APPLICATION_OCTET_STREAM : mediaType)
                .body(resource);
    }

    @DeleteMapping("/images/{imageId}")
    public ResponseEntity<Void> deleteQuestionImage(@PathVariable UUID imageId) {
        questionImageStorageService.deleteForTeacher(imageId, teacherAuthenticationService.getCurrentTeacher());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        quizService.delete(id, teacherAuthenticationService.getCurrentTeacher());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/publication")
    public ResponseEntity<QuizDto.Response> updatePublicationStatus(
            @PathVariable UUID id,
            @Valid @RequestBody QuizDto.PublicationUpdateRequest request) {
        return ResponseEntity.ok(quizService.updatePublicationStatus(id, request.getPublished(), teacherAuthenticationService.getCurrentTeacher()));
    }

    @PutMapping("/{id}/public-access")
    public ResponseEntity<QuizDto.Response> updatePublicAccess(@PathVariable UUID id,
            @Valid @RequestBody QuizDto.PublicAccessUpdateRequest request) {
        return ResponseEntity.ok(quizService.updatePublicAccess(id, request.getEnabled(), teacherAuthenticationService.getCurrentTeacher()));
    }

    @PutMapping("/{id}/archived")
    public ResponseEntity<QuizDto.Response> updateArchivedStatus(
            @PathVariable UUID id,
            @Valid @RequestBody QuizDto.PublicationUpdateRequest request) {
        return ResponseEntity.ok(quizService.updateArchivedStatus(id, request.getPublished(), teacherAuthenticationService.getCurrentTeacher()));
    }

    @PostMapping("/{id}/share")
    public ResponseEntity<Integer> shareQuiz(
            @PathVariable UUID id,
            @Valid @RequestBody QuizDto.ShareRequest request) {
        return ResponseEntity.ok(quizSharingService.shareQuizToTeachers(id, request.getTeacherIds(), teacherAuthenticationService.getCurrentTeacher()));
    }

    @PostMapping(value = "/generate", consumes = {"multipart/form-data"})
    public ResponseEntity<QuizDto.Request> generateWithAi(
            @Valid @ModelAttribute QuizGenerationRequestDto request,
            @RequestParam(value = "file", required = false) MultipartFile file) {
        val currentTeacher = teacherAuthenticationService.getCurrentTeacher();
        if (!currentTeacher.isAiEnabled()) {
            throw new IllegalStateException(Messages.text("backend.generazione.ai.disabilitata.per.questo.insegnante"));
        }
        request.setIncludeAiImages(currentTeacher.isImageUploadEnabled() && Boolean.TRUE.equals(request.getIncludeAiImages()));
        request.setImageSearchMode(currentTeacher.getImageSearchMode());
        val attachmentText = documentTextExtractorService.extractText(file);
        val wikipediaExtraction = wikipediaTextExtractorService.extractFromUrl(request.getTopic());

        var effectiveAttachmentText = attachmentText;
        if (wikipediaExtraction.extracted()) {
            request.setTopic(wikipediaExtraction.topic());
            effectiveAttachmentText = mergeAttachmentTexts(attachmentText, wikipediaExtraction.text());
        }

        return ResponseEntity.ok(quizGenerationApplicationService.generateQuiz(request, effectiveAttachmentText));
    }

    private String mergeAttachmentTexts(String first, String second) {
        if (first == null || first.isBlank()) {
            return second;
        }
        if (second == null || second.isBlank()) {
            return first;
        }
        return String.format("%s%n%n%s", first, second);
    }

}
