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
    const logContainer = document.getElementById('live-logs');
    const statusLabel = document.getElementById('log-status');
    const pathLabel = document.getElementById('log-path');
    const toggleRefreshBtn = document.getElementById('toggle-refresh-btn');
    const copyLogsBtn = document.getElementById('copy-logs-btn');
    let refreshPaused = false;
    let refreshIntervalId = null;

    const loadLogs = async () => {
        try {
            const response = await fetch('/api/teacher/logs/tail?lines=220', {
                headers: {'Accept': 'application/json'}
            });

            if (!response.ok) {
                statusLabel.textContent = QuizI18n.t('js.errore.caricamento.log') + response.status + ')';
                return;
            }

            const payload = await response.json();
            pathLabel.textContent = QuizI18n.t('js.percorso.log') + (payload.path || '-');

            if (payload.warning) {
                statusLabel.textContent = payload.warning;
            } else if (refreshPaused) {
                statusLabel.textContent = QuizI18n.t('js.refresh.in.pausa');
            } else {
                statusLabel.textContent = QuizI18n.t('js.updated.prefix') + new Date().toLocaleTimeString(document.documentElement.lang);
            }

            logContainer.textContent = (payload.lines || []).join('\n') || QuizI18n.t('js.nessuna.riga.disponibile');
            logContainer.scrollTop = logContainer.scrollHeight;
        } catch (error) {
            statusLabel.textContent = QuizI18n.t('js.errore.rete.durante.il.caricamento.dei.log');
        }
    };

    const toggleRefresh = () => {
        refreshPaused = !refreshPaused;
        if (refreshPaused) {
            if (refreshIntervalId !== null) {
                clearInterval(refreshIntervalId);
                refreshIntervalId = null;
            }
            toggleRefreshBtn.textContent = QuizI18n.t('js.riprendi.refresh');
            statusLabel.textContent = QuizI18n.t('js.refresh.in.pausa');
        } else {
            toggleRefreshBtn.textContent = QuizI18n.t('ui.stop.refresh');
            loadLogs();
            refreshIntervalId = setInterval(loadLogs, 2000);
        }
    };

    const copyLogsToClipboard = async () => {
        try {
            await navigator.clipboard.writeText(logContainer.textContent || '');
            copyLogsBtn.textContent = QuizI18n.t('js.copiato');
            setTimeout(() => {
                copyLogsBtn.textContent = QuizI18n.t('ui.copia.log');
            }, 1400);
        } catch (error) {
            statusLabel.textContent = QuizI18n.t('js.clipboard.non.disponibile.nel.browser');
        }
    };

    document.getElementById('refresh-logs-btn')?.addEventListener('click', loadLogs);
    toggleRefreshBtn?.addEventListener('click', toggleRefresh);
    copyLogsBtn?.addEventListener('click', copyLogsToClipboard);

    loadLogs();
    refreshIntervalId = setInterval(loadLogs, 2000);
})();
