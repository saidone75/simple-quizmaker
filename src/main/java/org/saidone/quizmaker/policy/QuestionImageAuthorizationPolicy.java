package org.saidone.quizmaker.policy;

import lombok.val;

import lombok.RequiredArgsConstructor;
import org.saidone.quizmaker.i18n.Messages;
import org.saidone.quizmaker.config.StudentAuthenticationToken;
import org.saidone.quizmaker.dto.QuestionDto;
import org.saidone.quizmaker.entity.Question;
import org.saidone.quizmaker.entity.Quiz;
import org.saidone.quizmaker.entity.Teacher;
import org.saidone.quizmaker.repository.QuizRepository;
import org.saidone.quizmaker.repository.TeacherRepository;
import org.saidone.quizmaker.repository.UploadedImageRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@Component("questionImageAuthorizationPolicy")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuestionImageAuthorizationPolicy {
    private static final String IMAGE_PATH = "/api/quizzes/images/";
    private final UploadedImageRepository uploadedImageRepository;
    private final QuizRepository quizRepository;
    private final TeacherRepository teacherRepository;
    private final TeacherAuthorizationPolicy teacherAuthorizationPolicy;

    public boolean canRead(UUID imageId) {
        val authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) return false;
        if (authentication instanceof StudentAuthenticationToken studentToken) {
            val student = studentToken.getPrincipal();
            return student != null && references(
                    quizRepository.findByTeacherAndPublishedTrueAndArchivedFalseOrderByCreatedAtDesc(student.getTeacher()), imageId);
        }
        if (authentication.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("ROLE_TEACHER"))) return false;
        return teacherRepository.findByUsernameIgnoreCase(authentication.getName())
                .map(teacher -> canUse(imageId, teacher)).orElse(false);
    }

    public boolean canDelete(UUID imageId, Teacher teacher) {
        if (!teacherAuthorizationPolicy.isTeacher(teacher) || !canUse(imageId, teacher)) return false;
        // Persisted quizzes must keep their images until their references are saved without them.
        return quizRepository.findAll().stream()
                .noneMatch(quiz -> references(List.of(quiz), imageId));
    }

    public void validateQuestions(List<QuestionDto> questions, Teacher teacher) {
        for (val question : questions) {
            validateReference(question.getImageId(), teacher);
            validateReference(imageIdFromUrl(question.getImageUrl()), teacher);
        }
    }

    private void validateReference(String value, Teacher teacher) {
        if (value == null || value.isBlank()) return;
        UUID imageId;
        try {
            imageId = UUID.fromString(value.trim());
        } catch (IllegalArgumentException _) {
            throw new AccessDeniedException(Messages.text("backend.riferimento.immagine.non.valido"));
        }
        if (!canUse(imageId, teacher)) throw new AccessDeniedException(Messages.text("backend.accesso.immagine.non.consentito"));
    }

    private boolean canUse(UUID imageId, Teacher teacher) {
        return uploadedImageRepository.findById(imageId).map(image -> {
            if (teacher.getId().equals(image.getTeacherId())) return true;
            return references(quizRepository.findAllByTeacherOrderByCreatedAtDesc(teacher), imageId);
        }).orElse(false);
    }

    public boolean referencesImage(Quiz quiz, UUID imageId) {
        return references(List.of(quiz), imageId);
    }

    private boolean references(List<Quiz> quizzes, UUID imageId) {
        return quizzes.stream().filter(quiz -> quiz.getQuestions() != null)
                .flatMap(quiz -> quiz.getQuestions().stream())
                .anyMatch(question -> references(question, imageId));
    }

    private boolean references(Question question, UUID imageId) {
        if (question == null) return false;
        return matches(question.getImageId(), imageId) || matches(imageIdFromUrl(question.getImageUrl()), imageId);
    }

    private boolean matches(String value, UUID imageId) {
        if (value == null) return false;
        try {
            return imageId.equals(UUID.fromString(value.trim()));
        } catch (IllegalArgumentException _) {
            return false;
        }
    }

    private String imageIdFromUrl(String url) {
        if (url == null || url.isBlank()) return null;
        try {
            val path = URI.create(url.trim()).getPath();
            return path != null && path.startsWith(IMAGE_PATH) ? path.substring(IMAGE_PATH.length()) : null;
        } catch (IllegalArgumentException _) {
            return null;
        }
    }
}
