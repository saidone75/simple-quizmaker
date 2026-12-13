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

(function () {
    const deleteModal = document.getElementById('delete-student-modal');
    const deleteModalSub = document.getElementById('delete-student-modal-sub');
    const deleteConfirmBtn = document.getElementById('delete-student-confirm-btn');

    const closeDeleteStudentModal = () => {
        if (deleteModal) {
            deleteModal.style.display = 'none';
        }
        if (deleteConfirmBtn) {
            deleteConfirmBtn.onclick = null;
        }
    };

    const printBtn = document.getElementById('print-students-btn');
    printBtn?.addEventListener('click', () => window.print());

    document.getElementById('create-student-form')?.addEventListener('submit', async (event) => {
        event.preventDefault();
        const input = document.getElementById('new-student-name');
        const fullName = (input?.value || '').trim();
        if (!fullName) {
            return;
        }

        showLoading(QuizI18n.t('js.creazione.studente'));
        try {
            const res = await apiFetch('/api/students', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json'
                },
                body: JSON.stringify({fullName})
            });
            const payload = await res.json();
            if (!res.ok) {
                throw new Error(payload.message || QuizI18n.t('js.errore.server'));
            }
            hideLoading();
            showToast(QuizI18n.t('js.studente.creato') + payload.loginKeyword);
            setTimeout(() => location.reload(), 700);
        } catch (e) {
            hideLoading();
            alert(QuizI18n.t('js.error.prefix') + e.message);
        }
    });

    const doDeleteStudent = async (studentId) => {
        closeDeleteStudentModal();
        showLoading(QuizI18n.t('js.eliminazione.studente'));
        try {
            const res = await apiFetch('/api/students/' + studentId, {
                method: 'DELETE'
            });
            if (!res.ok) {
                const payload = await res.json();
                throw new Error(payload.message || QuizI18n.t('js.errore.server'));
            }
            hideLoading();
            showToast(QuizI18n.t('js.studente.eliminato'));
            setTimeout(() => location.reload(), 700);
        } catch (e) {
            hideLoading();
            alert(QuizI18n.t('js.error.prefix') + e.message);
        }
    };

    document.querySelectorAll('.js-delete-student').forEach((button) => {
        button.addEventListener('click', () => {
            const studentId = button.dataset.id;
            const studentName = button.dataset.name || QuizI18n.t('js.questo.studente');
            if (!studentId || !deleteModal || !deleteModalSub || !deleteConfirmBtn) {
                return;
            }
            deleteModalSub.textContent = QuizI18n.t('js.stai.per.eliminare') + studentName + QuizI18n.t('js.questa.azione.non.puo.essere.annullata');
            deleteConfirmBtn.onclick = () => doDeleteStudent(studentId);
            deleteModal.style.display = 'flex';
        });
    });

    document.getElementById('close-delete-student-modal-btn')?.addEventListener('click', closeDeleteStudentModal);

    const regenerateStudentPassword = async (studentId) => {
        try {
            const res = await apiFetch('/api/students/' + studentId + '/regenerate-password', {
                method: 'POST'
            });
            const payload = await res.json();
            if (!res.ok) {
                throw new Error(payload.message || QuizI18n.t('js.errore.server'));
            }
            showToast(QuizI18n.t('js.nuova.parola.chiave') + payload.loginKeyword);
            setTimeout(() => location.reload(), 900);
        } catch (e) {
            alert(QuizI18n.t('js.error.prefix') + e.message);
        }
    };

    document.querySelectorAll('.js-regenerate-student-password').forEach((button) => {
        button.addEventListener('click', () => {
            const studentId = button.dataset.id;
            if (studentId) {
                regenerateStudentPassword(studentId);
            }
        });
    });

    document.getElementById('regenerate-all-passwords-btn')?.addEventListener('click', async () => {
        try {
            const res = await apiFetch('/api/students/regenerate-passwords', {
                method: 'POST'
            });
            if (!res.ok) {
                throw new Error(QuizI18n.t('js.errore.server'));
            }
            const regeneratedCount = await res.json();
            showToast(QuizI18n.t('js.password.rigenerate.per') + regeneratedCount + QuizI18n.t('js.students.suffix'));
            setTimeout(() => location.reload(), 700);
        } catch (e) {
            alert(QuizI18n.t('js.error.prefix') + e.message);
        }
    });

    const copyKeyword = async (keyword) => {
        if (!keyword) {
            return;
        }

        const normalizedKeyword = keyword.trim();
        if (!normalizedKeyword) {
            return;
        }

        if (navigator.clipboard?.writeText) {
            await navigator.clipboard.writeText(normalizedKeyword);
            return;
        }

        const textarea = document.createElement('textarea');
        textarea.value = normalizedKeyword;
        textarea.setAttribute('readonly', '');
        textarea.style.position = 'absolute';
        textarea.style.left = '-9999px';
        document.body.appendChild(textarea);
        textarea.select();
        document.execCommand('copy');
        document.body.removeChild(textarea);
    };

    document.querySelectorAll('.js-copy-keyword').forEach((keywordCell) => {
        keywordCell.addEventListener('click', async () => {
            const keyword = keywordCell.dataset.keyword || keywordCell.textContent;
            try {
                await copyKeyword(keyword || '');
                showToast(QuizI18n.t('js.parola.chiave.copiata.negli.appunti'));
            } catch (e) {
                alert(QuizI18n.t('js.errore.durante.la.copia.della.parola.chiave'));
            }
        });
    });
})();
