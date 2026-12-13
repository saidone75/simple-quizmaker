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
    const isAdmin = document.getElementById('dashboard-page-data')?.dataset.isAdmin === 'true';
    let quizIdToShare = null;

    const deleteModal = document.getElementById('delete-modal');
    const deleteModalSubText = document.getElementById('modal-sub-text');
    const deleteModalConfirmBtn = document.getElementById('modal-confirm-btn');

    const shareModal = document.getElementById('share-modal');
    const shareModalSubText = document.getElementById('share-modal-sub-text');
    const shareModalConfirmBtn = document.getElementById('share-modal-confirm-btn');
    const shareSelectAll = document.getElementById('share-select-all');

    const closeDeleteModal = () => {
        if (deleteModal) {
            deleteModal.style.display = 'none';
        }
        if (deleteModalConfirmBtn) {
            deleteModalConfirmBtn.onclick = null;
        }
    };

    const closeShareModal = () => {
        if (shareModal) {
            shareModal.style.display = 'none';
        }
        quizIdToShare = null;
        shareSelectAll.checked = false;
        document.querySelectorAll('.share-teacher-checkbox').forEach((checkbox) => {
            checkbox.checked = false;
        });
    };

    const syncShareSelectAll = () => {
        const checkboxes = Array.from(document.querySelectorAll('.share-teacher-checkbox'));
        const allChecked = checkboxes.length > 0 && checkboxes.every((cb) => cb.checked);
        shareSelectAll.checked = allChecked;
    };

    const toggleShareSelectAll = (checked) => {
        document.querySelectorAll('.share-teacher-checkbox').forEach((checkbox) => {
            checkbox.checked = checked;
        });
    };

    const doShareQuiz = async () => {
        const selectedTeacherIds = Array.from(document.querySelectorAll('.share-teacher-checkbox:checked'))
            .map((checkbox) => checkbox.value);
        if (!selectedTeacherIds.length) {
            alert(QuizI18n.t('js.seleziona.almeno.un.insegnante'));
            return;
        }

        const targetQuizId = quizIdToShare;
        closeShareModal();
        showLoading(QuizI18n.t('js.invio.quiz.in.corso'));
        try {
            const res = await apiFetch('/api/quizzes/' + targetQuizId + '/share', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json'
                },
                body: JSON.stringify({teacherIds: selectedTeacherIds})
            });
            if (!res.ok) {
                throw new Error(QuizI18n.t('js.errore.server'));
            }
            const copiedCount = await res.json();
            hideLoading();
            showToast(QuizI18n.t('js.quiz.inviato.a') + copiedCount + QuizI18n.t('js.insegnanti'));
        } catch (e) {
            hideLoading();
            alert(QuizI18n.t('js.error.prefix') + e.message);
        }
    };

    const doDelete = async (id) => {
        closeDeleteModal();
        showLoading(QuizI18n.t('js.eliminazione.in.corso'));
        try {
            const res = await apiFetch('/api/quizzes/' + id, {
                method: 'DELETE'
            });
            if (!res.ok) {
                throw new Error(QuizI18n.t('js.errore.server'));
            }
            hideLoading();
            showToast(QuizI18n.t('js.quiz.eliminato'));
            setTimeout(() => location.reload(), 1000);
        } catch (e) {
            hideLoading();
            alert(QuizI18n.t('js.error.prefix') + e.message);
        }
    };

    const toggleArchived = async (button) => {
        const id = button.dataset.id;
        const currentlyArchived = button.dataset.archived === 'true';
        const archived = !currentlyArchived;
        button.disabled = true;
        try {
            const res = await apiFetch('/api/quizzes/' + id + '/archived', {
                method: 'PUT',
                headers: {
                    'Content-Type': 'application/json'
                },
                body: JSON.stringify({published: archived})
            });
            if (!res.ok) {
                throw new Error(QuizI18n.t('js.errore.server'));
            }
            showToast(archived ? QuizI18n.t('js.quiz.archiviato') : QuizI18n.t('js.quiz.riattivato'));
            setTimeout(() => location.reload(), 700);
        } catch (e) {
            alert(QuizI18n.t('js.error.prefix') + e.message);
        } finally {
            button.disabled = false;
        }
    };

    const togglePublication = async (checkbox) => {
        const id = checkbox.dataset.id;
        const published = checkbox.checked;
        checkbox.disabled = true;
        try {
            const res = await apiFetch('/api/quizzes/' + id + '/publication', {
                method: 'PUT',
                headers: {
                    'Content-Type': 'application/json'
                },
                body: JSON.stringify({published})
            });
            if (!res.ok) {
                throw new Error(QuizI18n.t('js.errore.server'));
            }
            const card = checkbox.closest('.manage-card');
            card?.querySelectorAll(
                '.btn-edit-quiz, .btn-archive-quiz, .btn-delete-quiz'
            ).forEach(action => action.setAttribute('aria-disabled', String(published)));
            const publicationLabel = checkbox.closest('.btn-publish-toggle');
            if (publicationLabel) {
                const label = published ? QuizI18n.t('ui.nascondi.agli.studenti.2') : QuizI18n.t('ui.pubblica.per.gli.studenti.2');
                publicationLabel.title = label;
                publicationLabel.setAttribute('aria-label', label + ': ' +
                    (checkbox.closest('.manage-card')?.querySelector('.manage-card-title')?.textContent.trim() || 'quiz'));
            }
            showToast(published ? QuizI18n.t('js.quiz.pubblicato') : QuizI18n.t('js.quiz.nascosto.agli.studenti'));
        } catch (e) {
            checkbox.checked = !published;
            alert(QuizI18n.t('js.error.prefix') + e.message);
        } finally {
            checkbox.disabled = false;
        }
    };

    // Use aria-disabled so blocked actions can still explain how to enable them.
    document.addEventListener('click', (event) => {
        const action = event.target.closest('.manage-card .btn-icon-action[aria-disabled="true"]');
        if (!action) return;
        event.preventDefault();
        event.stopImmediatePropagation();
        const verb = action.classList.contains('btn-edit-quiz') ? QuizI18n.t('js.action.edit')
            : action.classList.contains('btn-archive-quiz') ? QuizI18n.t('js.action.archive') : QuizI18n.t('js.action.delete');
        showToast(QuizI18n.t('js.non.puoi.0.un.quiz.pubblicato' , verb));
    }, true);

    document.querySelectorAll('.js-open-delete-modal').forEach((button) => {
        button.addEventListener('click', () => {
            if (!deleteModal || !deleteModalSubText || !deleteModalConfirmBtn) {
                return;
            }
            const id = button.dataset.id;
            const title = button.dataset.title || QuizI18n.t('js.questo.quiz');
            deleteModalSubText.textContent = QuizI18n.t('js.stai.per.eliminare') + title + QuizI18n.t('js.questa.azione.non.puo.essere.annullata');
            deleteModalConfirmBtn.onclick = () => doDelete(id);
            deleteModal.style.display = 'flex';
        });
    });

    document.querySelectorAll('.js-open-share-modal').forEach((button) => {
        button.addEventListener('click', () => {
            if (!isAdmin || !shareModal || !shareModalSubText) {
                return;
            }
            quizIdToShare = button.dataset.id;
            const title = button.dataset.title || QuizI18n.t('js.questo.quiz');
            shareModalSubText.textContent = QuizI18n.t('js.seleziona.i.docenti.destinatari.per') + title + '".';
            shareModal.style.display = 'flex';
        });
    });

    document.querySelectorAll('.js-toggle-publication').forEach((checkbox) => {
        checkbox.addEventListener('change', () => {
            togglePublication(checkbox);
        });
    });

    document.querySelectorAll('.js-toggle-archive').forEach((button) => {
        button.addEventListener('click', () => {
            toggleArchived(button);
        });
    });

    document.querySelectorAll('.share-teacher-checkbox').forEach((checkbox) => {
        checkbox.addEventListener('change', syncShareSelectAll);
    });

    shareSelectAll?.addEventListener('change', () => {
        toggleShareSelectAll(shareSelectAll.checked);
    });

    shareModalConfirmBtn?.addEventListener('click', doShareQuiz);
    document.getElementById('close-delete-modal-btn')?.addEventListener('click', closeDeleteModal);
    document.getElementById('close-share-modal-btn')?.addEventListener('click', closeShareModal);
})();
