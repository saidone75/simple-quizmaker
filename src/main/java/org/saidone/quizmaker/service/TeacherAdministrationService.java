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

import lombok.RequiredArgsConstructor;
import lombok.val;
import net.datafaker.Faker;
import org.saidone.quizmaker.i18n.Messages;
import org.saidone.quizmaker.entity.Teacher;
import org.saidone.quizmaker.repository.TeacherRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TeacherAdministrationService {

    private final TeacherRepository teacherRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionRegistry sessionRegistry;

    private static final Faker FAKER = new Faker(Locale.ITALIAN);
    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional(readOnly = true)
    @PreAuthorize("@teacherAuthorizationPolicy.isAdmin(#actingTeacher)")
    public List<Teacher> findAllTeachers(Teacher actingTeacher) {
        return teacherRepository.findAllByOrderByCreatedAtAsc();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("@teacherAuthorizationPolicy.isAdmin(#actingTeacher)")
    public List<Teacher> findPendingApprovalTeachers(Teacher actingTeacher) {
        return teacherRepository.findAllByApprovalPendingTrueOrderByCreatedAtAsc();
    }

    @Transactional
    @PreAuthorize("@teacherAuthorizationPolicy.isAdmin(#actingTeacher)")
    public void updateTeacherAdminFlag(UUID targetTeacherId, boolean admin, Teacher actingTeacher) {
        if (targetTeacherId == null) {
            throw new IllegalArgumentException(Messages.text("backend.insegnante.non.valido"));
        }
        if (actingTeacher.getId().equals(targetTeacherId)) {
            throw new IllegalArgumentException(Messages.text("backend.non.puoi.modificare.il.tuo.ruolo.amministratore"));
        }

        val targetTeacher = teacherRepository.findById(targetTeacherId)
                .orElseThrow(() -> new IllegalArgumentException(Messages.text("backend.insegnante.non.trovato")));
        val changed = targetTeacher.isAdmin() != admin;
        targetTeacher.setAdmin(admin);
        teacherRepository.save(targetTeacher);
        if (changed) expireSessionsAfterCommit(targetTeacher.getUsername());
    }

    @Transactional
    @PreAuthorize("@teacherAuthorizationPolicy.isAdmin(#actingTeacher)")
    public void updateTeacherAiFlag(UUID targetTeacherId, boolean aiEnabled, Teacher actingTeacher) {
        if (targetTeacherId == null) {
            throw new IllegalArgumentException(Messages.text("backend.insegnante.non.valido"));
        }

        val targetTeacher = teacherRepository.findById(targetTeacherId)
                .orElseThrow(() -> new IllegalArgumentException(Messages.text("backend.insegnante.non.trovato")));
        targetTeacher.setAiEnabled(aiEnabled);
        teacherRepository.save(targetTeacher);
    }

    @Transactional
    @PreAuthorize("@teacherAuthorizationPolicy.isAdmin(#actingTeacher)")
    public void updateTeacherEnabledFlag(UUID targetTeacherId, boolean enabled, Teacher actingTeacher) {
        if (targetTeacherId == null) {
            throw new IllegalArgumentException(Messages.text("backend.insegnante.non.valido"));
        }
        if (actingTeacher.getId().equals(targetTeacherId) && !enabled) {
            throw new IllegalArgumentException(Messages.text("ui.non.puoi.disabilitare.il.tuo.account"));
        }

        val targetTeacher = teacherRepository.findById(targetTeacherId)
                .orElseThrow(() -> new IllegalArgumentException(Messages.text("backend.insegnante.non.trovato")));
        val changed = targetTeacher.isEnabled() != enabled;
        targetTeacher.setEnabled(enabled);
        teacherRepository.save(targetTeacher);
        if (changed) expireSessionsAfterCommit(targetTeacher.getUsername());
    }

    @Transactional
    @PreAuthorize("@teacherAuthorizationPolicy.isAdmin(#actingTeacher)")
    public void approveTeacherRegistration(UUID targetTeacherId, Teacher actingTeacher) {
        if (targetTeacherId == null) {
            throw new IllegalArgumentException(Messages.text("backend.insegnante.non.valido"));
        }

        val targetTeacher = teacherRepository.findById(targetTeacherId)
                .orElseThrow(() -> new IllegalArgumentException(Messages.text("backend.insegnante.non.trovato")));
        targetTeacher.setApprovalPending(false);
        targetTeacher.setEnabled(true);
        teacherRepository.save(targetTeacher);
    }

    @Transactional
    @PreAuthorize("@teacherAuthorizationPolicy.isAdmin(#actingTeacher)")
    public int approveAllPendingRegistrations(Teacher actingTeacher) {
        val pendingTeachers = teacherRepository.findAllByApprovalPendingTrueOrderByCreatedAtAsc();
        pendingTeachers.forEach(teacher -> {
            teacher.setApprovalPending(false);
            teacher.setEnabled(true);
        });
        teacherRepository.saveAll(pendingTeachers);
        return pendingTeachers.size();
    }

    @Transactional
    @PreAuthorize("@teacherAuthorizationPolicy.isAdmin(#actingTeacher)")
    public String resetTeacherPassword(UUID targetTeacherId, Teacher actingTeacher) {
        if (targetTeacherId == null) {
            throw new IllegalArgumentException(Messages.text("backend.insegnante.non.valido"));
        }

        val targetTeacher = teacherRepository.findById(targetTeacherId)
                .orElseThrow(() -> new IllegalArgumentException(Messages.text("backend.insegnante.non.trovato")));

        String temporaryPassword;
        do {
            temporaryPassword = String.format("%s%02d", FAKER.animal().name(), RANDOM.nextInt(100));
        } while (temporaryPassword.length() < 6 || temporaryPassword.length() > 16 || temporaryPassword.contains(" "));

        targetTeacher.setPassword(passwordEncoder.encode(temporaryPassword));
        teacherRepository.save(targetTeacher);
        expireSessionsAfterCommit(targetTeacher.getUsername());
        return temporaryPassword;
    }

    private void expireSessionsAfterCommit(String username) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    expireSessions(username);
                }
            });
        } else {
            expireSessions(username);
        }
    }

    private void expireSessions(String username) {
        for (val principal : sessionRegistry.getAllPrincipals()) {
            if (principal instanceof UserDetails user && user.getUsername().equalsIgnoreCase(username)) {
                sessionRegistry.getAllSessions(principal, false).forEach(SessionInformation::expireNow);
            }
        }
    }
}
