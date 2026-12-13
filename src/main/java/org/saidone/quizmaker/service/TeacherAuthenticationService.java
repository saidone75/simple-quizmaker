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

import org.saidone.quizmaker.i18n.Messages;
import org.saidone.quizmaker.dto.ClassBadgeRule;
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.jspecify.annotations.NullMarked;
import org.saidone.quizmaker.entity.Teacher;
import org.saidone.quizmaker.repository.TeacherRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TeacherAuthenticationService implements UserDetailsService {

    public static final String IMAGE_SEARCH_MODE_SIMPLE = "simple";
    public static final String IMAGE_SEARCH_MODE_ADVANCED = "advanced";

    private final TeacherRepository teacherRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void updateClassBadgeRules(List<ClassBadgeRule> rules) {
        val normalized = ClassBadgeRule.normalize(rules);
        val teacher = findCurrentTeacher();
        teacher.setClassBadgeRules(normalized);
        teacherRepository.save(teacher);
    }

    @Override
    @NullMarked
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        val teacher = teacherRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new UsernameNotFoundException(String.format(Messages.text("backend.insegnante.non.trovato.s"), username)));

        return new User(
                teacher.getUsername(),
                normalizeStoredPassword(teacher.getPassword()),
                teacher.isEnabled(),
                true,
                true,
                true,
                buildAuthorities(teacher)
        );
    }

    @Transactional
    public void register(String username, String rawPassword) {
        val normalizedUsername = username == null ? "" : username.trim().toLowerCase();
        if (normalizedUsername.isBlank()) {
            throw new IllegalArgumentException(Messages.text("backend.lo.username.e.obbligatorio"));
        }
        if (normalizedUsername.length() < 4) {
            throw new IllegalArgumentException(Messages.text("backend.lo.username.deve.avere.almeno.4.caratteri"));
        }
        if (rawPassword == null || rawPassword.length() < 6) {
            throw new IllegalArgumentException(Messages.text("backend.la.password.deve.avere.almeno.6.caratteri"));
        }
        if (teacherRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new IllegalArgumentException(Messages.text("backend.username.gia.in.uso"));
        }

        teacherRepository.save(Teacher.builder()
                .username(normalizedUsername)
                .password(passwordEncoder.encode(rawPassword))
                .admin(false)
                .aiEnabled(false)
                .enabled(false)
                .approvalPending(true)
                .imageUploadEnabled(false)
                .imageSearchMode(IMAGE_SEARCH_MODE_ADVANCED)
                .build());
    }

    @Transactional(readOnly = true)
    public Teacher getCurrentTeacher() {
        return findCurrentTeacher();
    }

    private Teacher findCurrentTeacher() {
        val authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || authentication instanceof AnonymousAuthenticationToken) {
            throw new IllegalStateException(Messages.text("backend.insegnante.non.autenticato"));
        }

        return teacherRepository.findByUsernameIgnoreCase(authentication.getName())
                .orElseThrow(() -> new IllegalStateException(String.format(Messages.text("backend.insegnante.non.trovato.s"), authentication.getName())));
    }

    @Transactional
    public void changePassword(Teacher teacher, String currentPassword, String newPassword) {
        if (teacher == null) {
            throw new IllegalArgumentException(Messages.text("backend.insegnante.non.valido"));
        }
        if (currentPassword == null || currentPassword.isBlank()) {
            throw new IllegalArgumentException(Messages.text("backend.la.password.attuale.e.obbligatoria"));
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException(Messages.text("backend.la.nuova.password.deve.avere.almeno.6.caratteri"));
        }

        val encodedPassword = normalizeStoredPassword(teacher.getPassword());
        if (!passwordEncoder.matches(currentPassword, encodedPassword)) {
            throw new IllegalArgumentException(Messages.text("backend.la.password.attuale.non.e.corretta"));
        }
        if (passwordEncoder.matches(newPassword, encodedPassword)) {
            throw new IllegalArgumentException(Messages.text("backend.la.nuova.password.deve.essere.diversa.da.quella"));
        }

        teacher.setPassword(passwordEncoder.encode(newPassword));
        teacherRepository.save(teacher);
    }

    @Transactional
    public void updateThemePreference(Teacher teacher, String themePreference) {
        if (teacher == null) {
            throw new IllegalArgumentException(Messages.text("backend.insegnante.non.valido"));
        }

        val normalizedTheme = themePreference == null ? "" : themePreference.trim().toLowerCase();
        switch (normalizedTheme) {
            case "light", "dark", "zenburn", "true-summer" -> teacher.setThemePreference(normalizedTheme);
            case "" -> teacher.setThemePreference(null);
            default -> throw new IllegalArgumentException(Messages.text("backend.tema.non.valido"));
        }
        teacherRepository.save(teacher);
    }

    @Transactional
    public void updatePublicQuizzesPreference(Teacher teacher, boolean enabled) {
        if (teacher == null) {
            throw new IllegalArgumentException(Messages.text("backend.insegnante.non.valido"));
        }
        teacher.setPublicQuizzesEnabled(enabled);
        teacherRepository.save(teacher);
    }

    @Transactional
    public void updateImageUploadPreference(Teacher teacher, boolean imageUploadEnabled) {
        if (teacher == null) {
            throw new IllegalArgumentException(Messages.text("backend.insegnante.non.valido"));
        }
        teacher.setImageUploadEnabled(imageUploadEnabled);
        teacherRepository.save(teacher);
    }

    @Transactional
    public void updateImageSearchModePreference(Teacher teacher, String imageSearchMode) {
        if (teacher == null) {
            throw new IllegalArgumentException(Messages.text("backend.insegnante.non.valido"));
        }
        teacher.setImageSearchMode(normalizeImageSearchMode(imageSearchMode));
        teacherRepository.save(teacher);
    }

    public String normalizeImageSearchMode(String imageSearchMode) {
        val normalizedMode = imageSearchMode == null ? "" : imageSearchMode.trim().toLowerCase();
        return switch (normalizedMode) {
            case "", IMAGE_SEARCH_MODE_ADVANCED -> IMAGE_SEARCH_MODE_ADVANCED;
            case IMAGE_SEARCH_MODE_SIMPLE -> IMAGE_SEARCH_MODE_SIMPLE;
            default -> throw new IllegalArgumentException(Messages.text("backend.modalita.ricerca.immagini.non.valida"));
        };
    }

    private List<GrantedAuthority> buildAuthorities(Teacher teacher) {
        if (teacher.isAdmin()) {
            return List.of(
                    new SimpleGrantedAuthority("ROLE_TEACHER"),
                    new SimpleGrantedAuthority("ROLE_ADMIN")
            );
        }
        return List.of(new SimpleGrantedAuthority("ROLE_TEACHER"));
    }

    private String normalizeStoredPassword(String encodedPassword) {
        if (encodedPassword == null) {
            return "";
        }
        if (encodedPassword.startsWith("{bcrypt}")) {
            return encodedPassword.substring(8);
        }
        return encodedPassword;
    }

}
