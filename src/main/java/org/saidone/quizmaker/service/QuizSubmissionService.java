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

package org.saidone.quizmaker.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.saidone.quizmaker.i18n.Messages;
import org.saidone.quizmaker.dto.QuizSubmissionDto;
import org.saidone.quizmaker.entity.Quiz;
import org.saidone.quizmaker.entity.QuizSubmission;
import org.saidone.quizmaker.entity.Student;
import org.saidone.quizmaker.entity.Teacher;
import org.saidone.quizmaker.repository.QuizRepository;
import org.saidone.quizmaker.repository.QuizSubmissionRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class QuizSubmissionService {

    private final QuizRepository quizRepository;
    private final QuizSubmissionRepository quizSubmissionRepository;
    private final StudentBadgeService studentBadgeService;

    @Transactional(readOnly = true)
    public Set<UUID> findLockedQuizIdsForStudent(Student student) {
        return quizSubmissionRepository.findByStudent(student)
                .stream()
                .filter(s -> !Boolean.TRUE.equals(s.getUnlocked()))
                .map(s -> s.getQuiz().getId())
                .collect(java.util.stream.Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public Set<UUID> findObsoleteQuizIdsForStudent(Student student) {
        return quizSubmissionRepository.findByStudent(student).stream()
                .filter(s -> s.getVersion() < s.getQuiz().getVersion())
                .map(s -> s.getQuiz().getId())
                .collect(java.util.stream.Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public QuizSubmissionDto.Review review(UUID quizId, Student student) {
        val quiz = quizRepository.findByIdAndTeacherAndPublishedTrueAndArchivedFalse(quizId, student.getTeacher())
                .orElseThrow(() -> new EntityNotFoundException(Messages.text("backend.quiz.non.trovato")));
        val submission = quizSubmissionRepository.findByStudentIdAndQuizId(student.getId(), quizId)
                .orElseThrow(() -> new EntityNotFoundException(Messages.text("backend.quiz.non.ancora.completato")));
        val obsolete = submission.getVersion() < quiz.getVersion();
        return new QuizSubmissionDto.Review(obsolete ? List.of() : submission.getAnswers(), submission.getScore(),
                submission.getTotalQuestions(), submission.getVersion(), quiz.getVersion(), obsolete, submission.getSubmittedAt());
    }

    @Transactional
    public QuizSubmissionDto.Response submit(UUID quizId, Student student, List<Integer> answers) {
        val quiz = quizRepository.findByIdAndTeacherAndPublishedTrueAndArchivedFalse(quizId, student.getTeacher())
                .orElseThrow(() -> new EntityNotFoundException(String.format(Messages.text("backend.quiz.non.trovato.s"), quizId)));

        val existingSubmission = quizSubmissionRepository.findByStudentIdAndQuizId(student.getId(), quizId);
        if (existingSubmission.isPresent() && !Boolean.TRUE.equals(existingSubmission.get().getUnlocked())) {
            throw new IllegalStateException(Messages.text("backend.quiz.gia.completato.la.maestra.deve.sbloccarlo"));
        }

        int score = calculateScore(quiz, answers);

        val submission = existingSubmission.orElseGet(() -> QuizSubmission.builder()
                .student(student)
                .quiz(quiz)
                .build());

        submission.setAnswers(answers == null ? List.of() : answers);
        submission.setVersion(quiz.getVersion());
        submission.setScore(score);
        submission.setTotalQuestions(quiz.getQuestions().size());
        submission.setUnlocked(false);
        val completedAt = LocalDateTime.now(ZoneId.systemDefault());
        submission.setSubmittedAt(completedAt);
        quizSubmissionRepository.save(submission);
        val newBadges = studentBadgeService.recordCompletion(quiz, student, score,
                quiz.getQuestions().size(), completedAt);

        return new QuizSubmissionDto.Response(quiz.getId(), score, quiz.getQuestions().size(), true, newBadges);
    }

    @Transactional(readOnly = true)
    public List<ResultRow> findAllResults(Teacher teacher) {
        return quizSubmissionRepository.findAllByStudentTeacherAndQuizArchivedFalseOrderBySubmittedAtDesc(teacher)
                .stream()
                .map(s -> new ResultRow(
                        s.getStudent().getId(),
                        s.getStudent().getFullName(),
                        s.getQuiz().getId(),
                        s.getQuiz().getTitle(),
                        s.getScore(),
                        s.getTotalQuestions(),
                        s.getAnswers(),
                        s.getSubmittedAt(),
                        Boolean.TRUE.equals(s.getUnlocked()),
                        s.getVersion(),
                        s.getQuiz().getVersion()
                ))
                .toList();
    }

    @Transactional
    @PreAuthorize("@teacherAuthorizationPolicy.canManageQuiz(#quizId, #teacher)")
    public void unlockQuizForStudent(UUID studentId, UUID quizId, Teacher teacher) {
        val submission = quizSubmissionRepository.findByStudentIdAndQuizIdAndStudentTeacherAndQuizTeacher(studentId, quizId, teacher, teacher)
                .orElseThrow(() -> new EntityNotFoundException(Messages.text("backend.consegna.non.trovata.per.studente.quiz")));
        submission.setUnlocked(true);
        quizSubmissionRepository.save(submission);
    }

    @Transactional
    @PreAuthorize("@teacherAuthorizationPolicy.canManageQuiz(#quizId, #teacher)")
    public int unlockAllForQuiz(UUID quizId, Teacher teacher) {
        val submissions = quizSubmissionRepository.findByQuizIdAndUnlockedFalseAndQuizTeacher(quizId, teacher);
        submissions.forEach(submission -> submission.setUnlocked(true));
        quizSubmissionRepository.saveAll(submissions);
        return submissions.size();
    }

    public record ResultRow(
            UUID studentId,
            String studentName,
            UUID quizId,
            String quizTitle,
            Integer score,
            Integer totalQuestions,
            List<Integer> answers,
            LocalDateTime submittedAt,
            boolean unlocked,
            int version,
            int currentVersion
    ) {
        public boolean obsolete() {
            return version < currentVersion;
        }
    }

    private int calculateScore(Quiz quiz, List<Integer> answers) {
        if (answers == null) {
            return 0;
        }
        int score = 0;
        int max = Math.min(answers.size(), quiz.getQuestions().size());
        for (int i = 0; i < max; i++) {
            val given = answers.get(i);
            val expected = quiz.getQuestions().get(i).getAnswer();
            if (Objects.equals(given, expected)) {
                score++;
            }
        }
        return score;
    }
}
