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

document.getElementById('public-access-enabled')?.addEventListener('change', (event) => {
    event.currentTarget.form?.requestSubmit();
});

document.getElementById('copy-public-quiz-link')?.addEventListener('click', async () => {
    const input = document.getElementById('public-quiz-link');
    try {
        await navigator.clipboard.writeText(input.value);
        showToast(QuizI18n.t('js.link.copiato'));
    } catch (error) {
        console.warn('Copia automatica del link non disponibile', error);
        input.focus();
        input.select();
        showToast(QuizI18n.t('js.link.selezionato.copialo.con.il.comando.copia'));
    }
});
