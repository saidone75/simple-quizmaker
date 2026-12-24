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

import org.saidone.quizmaker.i18n.Messages;
import org.saidone.quizmaker.dto.ClassBadgeRule;
import org.saidone.quizmaker.service.StudentBadgeEvaluator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.apache.logging.log4j.util.Strings;
import org.saidone.quizmaker.dto.QuizDto;
import org.saidone.quizmaker.service.QuizService;
import org.saidone.quizmaker.service.QuizSubmissionService;
import org.saidone.quizmaker.service.StudentService;
import org.saidone.quizmaker.service.TeacherAdministrationService;
import org.saidone.quizmaker.service.TeacherAuthenticationService;
import org.saidone.quizmaker.service.TeacherLifecycleService;
import org.springframework.boot.SpringBootVersion;
import org.springframework.boot.info.BuildProperties;
import org.saidone.quizmaker.dto.QuizBadgeDefinition;
import org.springframework.core.SpringVersion;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.lang.management.ManagementFactory;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.FORBIDDEN;

@Controller
@RequiredArgsConstructor
public class TeacherDashboardWebController {

    private final QuizService quizService;
    private final QuizSubmissionService quizSubmissionService;
    private final StudentService studentService;
    private final ObjectMapper objectMapper;
    private final BuildProperties buildProperties;
    private final TeacherAuthenticationService teacherAuthenticationService;
    private final TeacherAdministrationService teacherAdministrationService;
    private final TeacherLifecycleService teacherLifecycleService;

    @ModelAttribute("teacherThemePreference")
    public String teacherThemePreference() {
        val preference = teacherAuthenticationService.getCurrentTeacher().getThemePreference();
        return preference == null || preference.isBlank() ? "light" : preference;
    }

    @ModelAttribute("teacherImageUploadEnabled")
    public boolean teacherImageUploadEnabled() {
        return teacherAuthenticationService.getCurrentTeacher().isImageUploadEnabled();
    }

    @ModelAttribute("teacherImageSearchMode")
    public String teacherImageSearchMode() {
        return teacherAuthenticationService.normalizeImageSearchMode(
                teacherAuthenticationService.getCurrentTeacher().getImageSearchMode()
        );
    }

    @ModelAttribute("teacherPublicQuizzesEnabled")
    public boolean teacherPublicQuizzesEnabled() {
        return teacherAuthenticationService.getCurrentTeacher().isPublicQuizzesEnabled();
    }

    @ModelAttribute("teacherAiEnabled")
    public boolean teacherAiEnabled() {
        return teacherAuthenticationService.getCurrentTeacher().isAiEnabled();
    }

    @GetMapping("/teacher")
    public String adminDashboard(Model model) {
        val currentTeacher = teacherAuthenticationService.getCurrentTeacher();
        val quizzes = quizService.findAllForAdmin(currentTeacher);
        model.addAttribute("quizzes", quizzes.stream().filter(quiz -> !Boolean.TRUE.equals(quiz.getArchived())).toList());
        model.addAttribute("archivedQuizzes", quizzes.stream().filter(quiz -> Boolean.TRUE.equals(quiz.getArchived())).toList());
        model.addAttribute("isAdmin", currentTeacher.isAdmin());
        if (currentTeacher.isAdmin()) {
            val shareTeachers = teacherAdministrationService.findAllTeachers(currentTeacher).stream()
                    .filter(teacher -> !teacher.getId().equals(currentTeacher.getId()))
                    .map(teacher -> new ShareTeacherOption(teacher.getId(), teacher.getUsername()))
                    .toList();
            model.addAttribute("shareTeachers", shareTeachers);
        } else {
            model.addAttribute("shareTeachers", List.of());
        }
        return "admin/dashboard";
    }

    @GetMapping("/teacher/students")
    public String adminStudents(Model model) {
        val teacher = teacherAuthenticationService.getCurrentTeacher();
        model.addAttribute("students", studentService.findAll(teacher));
        model.addAttribute("classBadgeSettings", StudentBadgeEvaluator.settings(teacher.getClassBadgeRules()));
        return "admin/students";
    }

    @PostMapping("/teacher/students/badges")
    public String updateClassBadges(@RequestParam List<String> badgeId, @RequestParam List<Integer> target,
                                   @RequestParam(defaultValue = "") List<String> enabled,
                                   RedirectAttributes redirect) {
        try {
            if (badgeId.size() != target.size()) throw new IllegalArgumentException(Messages.text("backend.badge.rules.incomplete"));
            val rules = new ArrayList<ClassBadgeRule>();
            for (int i = 0; i < badgeId.size(); i++) {
                rules.add(new ClassBadgeRule(badgeId.get(i), enabled.contains(badgeId.get(i)), target.get(i)));
            }
            teacherAuthenticationService.updateClassBadgeRules(rules);
            redirect.addFlashAttribute("badgeSettingsSuccess", Messages.text("backend.badge.settings.saved"));
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("badgeSettingsError", e.getMessage());
        }
        return "redirect:/teacher/students";
    }

    @GetMapping("/teacher/logs")
    public String adminLogs() {
        return "admin/logs";
    }

    @GetMapping("/teacher/results")
    public String adminResults(Model model) {
        val currentTeacher = teacherAuthenticationService.getCurrentTeacher();
        val results = quizSubmissionService.findAllResults(currentTeacher);
        val quizzesById = quizService.findAllForAdmin(currentTeacher).stream()
                .filter(quiz -> !Boolean.TRUE.equals(quiz.getArchived()))
                .collect(Collectors.toMap(
                        QuizDto.Response::getId,
                        quiz -> quiz,
                        (left, right) -> left,
                        LinkedHashMap::new
                ));
        val totalStudents = studentService.findAll(currentTeacher).size();

        val groupedResults = results.stream()
                .collect(Collectors.groupingBy(
                        QuizSubmissionService.ResultRow::quizId,
                        LinkedHashMap::new,
                        Collectors.toList()))
                .entrySet()
                .stream()
                .filter(entry -> quizzesById.containsKey(entry.getKey()))
                .map(entry -> new QuizResultGroup(
                        entry.getKey(),
                        entry.getValue().getFirst().quizTitle(),
                        entry.getValue(),
                        buildAnalytics(entry.getKey(), entry.getValue(), quizzesById, totalStudents)))
                .toList();

        model.addAttribute("groupedResults", groupedResults);
        return "admin/results";
    }

    private QuizResultAnalytics buildAnalytics(UUID quizId,
                                               List<QuizSubmissionService.ResultRow> results,
                                               Map<UUID, QuizDto.Response> quizzesById,
                                               int totalStudents) {
        val currentResults = results == null ? List.<QuizSubmissionService.ResultRow>of()
                : results.stream().filter(result -> !result.obsolete()).toList();
        final int totalQuestions = resolveTotalQuestions(quizId, currentResults, quizzesById);
        val completionRate = String.format(Locale.ROOT, Messages.text("backend.analytics.completion"), currentResults.size(), Math.max(totalStudents, 0));

        if (currentResults.isEmpty()) {
            return new QuizResultAnalytics(
                    String.format(Locale.ROOT, Messages.text("backend.analytics.average"), 0D, totalQuestions),
                    completionRate,
                    List.of(),
                    Messages.text("backend.analytics.noData"));
        }

        val averageScore = currentResults.stream()
                .mapToDouble(result -> result.score() == null ? 0D : result.score())
                .average()
                .orElse(0D);

        val difficultQuestionsData = buildDifficultQuestions(quizId, currentResults, quizzesById);
        val difficultQuestions = difficultQuestionsData.questions();
        final String difficultQuestionsMessage;
        if (difficultQuestions.isEmpty()) {
            val messageKey = difficultQuestionsData.hasAttempts()
                    ? "backend.analytics.allCorrect"
                    : "backend.analytics.noData";
            difficultQuestionsMessage = Messages.text(messageKey);
        } else {
            difficultQuestionsMessage = "";
        }

        return new QuizResultAnalytics(
                String.format(Locale.ROOT, Messages.text("backend.analytics.average"), averageScore, totalQuestions),
                completionRate,
                difficultQuestions,
                difficultQuestionsMessage
        );
    }

    private int resolveTotalQuestions(UUID quizId,
                                      List<QuizSubmissionService.ResultRow> results,
                                      Map<UUID, QuizDto.Response> quizzesById) {
        val quiz = quizzesById.get(quizId);
        if (quiz != null && quiz.getQuestions() != null) {
            return quiz.getQuestions().size();
        }

        if (results == null || results.isEmpty()) {
            return 0;
        }

        return results.stream()
                .map(QuizSubmissionService.ResultRow::totalQuestions)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0);
    }

    private DifficultQuestionsData buildDifficultQuestions(UUID quizId,
                                                           List<QuizSubmissionService.ResultRow> results,
                                                           Map<UUID, QuizDto.Response> quizzesById) {
        val quiz = quizzesById.get(quizId);
        if (quiz == null || quiz.getQuestions() == null || quiz.getQuestions().isEmpty()) {
            return new DifficultQuestionsData(List.of(), false);
        }

        val stats = new ArrayList<QuestionStats>(quiz.getQuestions().size());
        for (int i = 0; i < quiz.getQuestions().size(); i++) {
            stats.add(new QuestionStats(i, quiz.getQuestions().get(i).getText(), 0, 0));
        }

        for (val result : results) {
            if (result.answers() == null) {
                continue;
            }
            int max = Math.min(result.answers().size(), quiz.getQuestions().size());
            for (int i = 0; i < max; i++) {
                val given = result.answers().get(i);
                val expected = quiz.getQuestions().get(i).getAnswer();
                val current = stats.get(i);
                int attempts = current.attempts() + 1;
                int errors = current.errors() + (Objects.equals(given, expected) ? 0 : 1);
                stats.set(i, new QuestionStats(current.index(), current.text(), attempts, errors));
            }
        }

        val attemptedStats = stats.stream()
                .filter(stat -> stat.attempts() > 0);
        val difficultQuestions = attemptedStats
                .filter(stat -> stat.errors() > 0)
                .sorted((left, right) -> {
                    val leftRate = (double) left.errors() / left.attempts();
                    val rightRate = (double) right.errors() / right.attempts();
                    return Double.compare(rightRate, leftRate);
                })
                .limit(3)
                .map(stat -> new DifficultQuestion(
                        stat.index() + 1,
                        stat.text() == null || stat.text().isBlank() ? Messages.text("backend.question.empty") : stat.text(),
                        Messages.text("backend.analytics.errors", stat.errors(), stat.attempts())
                ))
                .toList();
        val hasAttempts = stats.stream().anyMatch(stat -> stat.attempts() > 0);
        return new DifficultQuestionsData(difficultQuestions, hasAttempts);
    }

    @GetMapping("/teacher/profile")
    public String teacherProfilePage() {
        return "admin/profile";
    }

    @PostMapping("/teacher/profile/password")
    public String changeTeacherPassword(@RequestParam("currentPassword") String currentPassword,
                                        @RequestParam("newPassword") String newPassword,
                                        @RequestParam("confirmPassword") String confirmPassword,
                                        Model model) {
        if (!newPassword.equals(confirmPassword)) {
            model.addAttribute("profileError", Messages.text("backend.password.new.mismatch"));
            return "admin/profile";
        }

        try {
            teacherAuthenticationService.changePassword(teacherAuthenticationService.getCurrentTeacher(), currentPassword, newPassword);
            model.addAttribute("profileSuccess", Messages.text("backend.password.updated"));
            return "admin/profile";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("profileError", ex.getMessage());
            return "admin/profile";
        }
    }

    @PostMapping("/teacher/profile/theme")
    public String updateTeacherTheme(@RequestParam("themePreference") String themePreference,
                                     RedirectAttributes redirectAttributes) {
        try {
            teacherAuthenticationService.updateThemePreference(teacherAuthenticationService.getCurrentTeacher(), themePreference);
            return "redirect:/teacher/profile";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("profileError", ex.getMessage());
            return "redirect:/teacher/profile";
        }
    }

    @PostMapping("/teacher/profile/public-quizzes")
    public String updatePublicQuizzesPreference(@RequestParam(defaultValue = "false") boolean publicQuizzesEnabled) {
        teacherAuthenticationService.updatePublicQuizzesPreference(teacherAuthenticationService.getCurrentTeacher(), publicQuizzesEnabled);
        return "redirect:/teacher/profile";
    }

    @PostMapping("/teacher/profile/image-upload")
    public String updateTeacherImageUploadPreference(@RequestParam(value = "imageUploadEnabled", defaultValue = "false") boolean imageUploadEnabled) {
        teacherAuthenticationService.updateImageUploadPreference(teacherAuthenticationService.getCurrentTeacher(), imageUploadEnabled);
        return "redirect:/teacher/profile";
    }

    @PostMapping("/teacher/profile/image-search-mode")
    public String updateTeacherImageSearchModePreference(@RequestParam("imageSearchMode") String imageSearchMode,
                                                         RedirectAttributes redirectAttributes) {
        val teacher = teacherAuthenticationService.getCurrentTeacher();
        if (!teacher.isAiEnabled() || !teacher.isImageUploadEnabled()) {
            return "redirect:/teacher/profile";
        }
        try {
            teacherAuthenticationService.updateImageSearchModePreference(teacher, imageSearchMode);
            return "redirect:/teacher/profile";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("profileError", ex.getMessage());
            return "redirect:/teacher/profile";
        }
    }

    @GetMapping("/teacher/quiz/new")
    public String newQuiz(Model model) {
        model.addAttribute("aiEnabled", teacherAuthenticationService.getCurrentTeacher().isAiEnabled());
        model.addAttribute("quizQuestionsJson", "[]");
        model.addAttribute("quizBadgesJson", serializeQuestions(QuizBadgeDefinition.defaults()));
        return "admin/quiz-editor";
    }

    @GetMapping("/teacher/quiz/{id}/edit")
    public String editQuiz(@PathVariable UUID id, Model model) {
        model.addAttribute("aiEnabled", teacherAuthenticationService.getCurrentTeacher().isAiEnabled());
        val quiz = quizService.findByIdForTeacher(id, teacherAuthenticationService.getCurrentTeacher());
        if (Boolean.TRUE.equals(quiz.getPublished())) {
            return "redirect:/teacher";
        }
        model.addAttribute("quiz", quiz);
        model.addAttribute("quizQuestionsJson", serializeQuestions(quiz.getQuestions()));
        model.addAttribute("quizBadgesJson", serializeQuestions(quiz.getBadges()));
        return "admin/quiz-editor";
    }

    @GetMapping("/teacher/system")
    public String systemPage() {
        ensureAdmin();
        return "admin/system";
    }

    @GetMapping("/teacher/system/teachers")
    public String teacherManagementPage(Model model) {
        ensureAdmin();
        val currentTeacher = teacherAuthenticationService.getCurrentTeacher();
        val teachers = teacherAdministrationService.findAllTeachers(currentTeacher).stream()
                .filter(teacher -> !teacher.isApprovalPending())
                .toList();
        val pendingTeachers = teacherAdministrationService.findPendingApprovalTeachers(currentTeacher);
        model.addAttribute("teachers", teachers);
        model.addAttribute("pendingTeachers", pendingTeachers);
        model.addAttribute("currentTeacherId", currentTeacher.getId());
        return "admin/system-teachers";
    }

    @PostMapping("/teacher/system/teachers/{id}/admin")
    public String updateTeacherAdminFlag(@PathVariable UUID id,
                                         @RequestParam("admin") boolean admin) {
        ensureAdmin();
        teacherAdministrationService.updateTeacherAdminFlag(id, admin, teacherAuthenticationService.getCurrentTeacher());
        return "redirect:/teacher/system/teachers";
    }

    @PostMapping("/teacher/system/teachers/{id}/ai")
    public String updateTeacherAiFlag(@PathVariable UUID id,
                                      @RequestParam("aiEnabled") boolean aiEnabled) {
        ensureAdmin();
        teacherAdministrationService.updateTeacherAiFlag(id, aiEnabled, teacherAuthenticationService.getCurrentTeacher());
        return "redirect:/teacher/system/teachers";
    }

    @PostMapping("/teacher/system/teachers/{id}/enabled")
    public String updateTeacherEnabledFlag(@PathVariable UUID id,
                                           @RequestParam("enabled") boolean enabled) {
        ensureAdmin();
        teacherAdministrationService.updateTeacherEnabledFlag(id, enabled, teacherAuthenticationService.getCurrentTeacher());
        return "redirect:/teacher/system/teachers";
    }

    @PostMapping("/teacher/system/teachers/{id}/reset-password")
    public String resetTeacherPassword(@PathVariable UUID id,
                                       RedirectAttributes redirectAttributes) {
        ensureAdmin();
        val temporaryPassword = teacherAdministrationService.resetTeacherPassword(id, teacherAuthenticationService.getCurrentTeacher());
        redirectAttributes.addFlashAttribute("teacherResetSuccess", String.format(Messages.text("backend.password.reset"), temporaryPassword));
        return "redirect:/teacher/system/teachers";
    }

    @PostMapping("/teacher/system/teachers/{id}/delete")
    public String deleteTeacher(@PathVariable UUID id) {
        ensureAdmin();
        teacherLifecycleService.deleteTeacherCompletely(id, teacherAuthenticationService.getCurrentTeacher());
        return "redirect:/teacher/system/teachers";
    }

    @PostMapping("/teacher/system/teachers/{id}/approve")
    public String approveTeacherRegistration(@PathVariable UUID id) {
        ensureAdmin();
        teacherAdministrationService.approveTeacherRegistration(id, teacherAuthenticationService.getCurrentTeacher());
        return "redirect:/teacher/system/teachers";
    }

    @PostMapping("/teacher/system/teachers/approve-all")
    public String approveAllTeacherRegistrations(RedirectAttributes redirectAttributes) {
        ensureAdmin();
        int approvedCount = teacherAdministrationService.approveAllPendingRegistrations(teacherAuthenticationService.getCurrentTeacher());
        redirectAttributes.addFlashAttribute(
                "teacherApprovalSuccess",
                String.format(Messages.text("backend.teachers.approved"), approvedCount)
        );
        return "redirect:/teacher/system/teachers";
    }

    @GetMapping({"/about", "/teacher/about", "/teacher/system/about"})
    public String aboutPage(Model model) {
        ensureAdmin();
        val runtime = Runtime.getRuntime();
        model.addAttribute("appVersion", getAppVersion());
        model.addAttribute("buildTime", getBuildTime());
        model.addAttribute("springBootVersion", SpringBootVersion.getVersion());
        model.addAttribute("springFrameworkVersion", SpringVersion.getVersion());
        model.addAttribute("javaVersion", System.getProperty("java.version"));
        model.addAttribute("javaVendor", System.getProperty("java.vendor"));
        model.addAttribute("jvmName", System.getProperty("java.vm.name"));
        model.addAttribute("jvmVersion", System.getProperty("java.vm.version"));
        model.addAttribute("heapMaxMb", runtime.maxMemory() / (1024 * 1024));
        model.addAttribute("heapTotalMb", runtime.totalMemory() / (1024 * 1024));
        model.addAttribute("heapFreeMb", runtime.freeMemory() / (1024 * 1024));
        model.addAttribute("uptime", formatUptime(ManagementFactory.getRuntimeMXBean().getUptime()));
        model.addAttribute("osName", System.getProperty("os.name"));
        model.addAttribute("osVersion", System.getProperty("os.version"));
        model.addAttribute("osArch", System.getProperty("os.arch"));
        model.addAttribute("availableProcessors", runtime.availableProcessors());
        return "admin/about";
    }

    @ExceptionHandler(ResponseStatusException.class)
    public String handleResponseStatusException(ResponseStatusException ex) {
        if (ex.getStatusCode() == FORBIDDEN) {
            return "redirect:/teacher";
        }
        throw ex;
    }

    private void ensureAdmin() {
        if (!teacherAuthenticationService.getCurrentTeacher().isAdmin()) {
            throw new ResponseStatusException(FORBIDDEN);
        }
    }

    private String getAppVersion() {
        return buildProperties != null ? buildProperties.getVersion() : Strings.EMPTY;
    }

    private String getBuildTime() {
        if (buildProperties == null || buildProperties.getTime() == null) {
            return Strings.EMPTY;
        }

        return DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")
                .withZone(ZoneId.systemDefault())
                .format(buildProperties.getTime());
    }

    private String formatUptime(long uptimeMillis) {
        int totalMinutes = Math.toIntExact(uptimeMillis / 1000 / 60);
        int days = totalMinutes / (24 * 60);
        int hours = (totalMinutes % (24 * 60)) / 60;
        int minutes = totalMinutes % 60;

        return String.format(Messages.text("backend.uptime"), days, hours, minutes);
    }

    private String serializeQuestions(Object questions) {
        try {
            return objectMapper.writeValueAsString(questions);
        } catch (JsonProcessingException _) {
            return "[]";
        }
    }

    private record QuizResultGroup(UUID quizId,
                                   String quizTitle,
                                   List<QuizSubmissionService.ResultRow> results,
                                   QuizResultAnalytics analytics) {
    }

    private record QuizResultAnalytics(String averageScore,
                                       String completionRate,
                                       List<DifficultQuestion> difficultQuestions,
                                       String difficultQuestionsMessage) {
    }

    private record DifficultQuestion(int position, String text, String errorsSummary) {
    }

    private record DifficultQuestionsData(List<DifficultQuestion> questions, boolean hasAttempts) {
    }

    private record QuestionStats(int index, String text, int attempts, int errors) {
    }

    private record ShareTeacherOption(UUID id, String username) {
    }
}
