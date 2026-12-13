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

let isPublicQuiz = document.getElementById('public-quiz-data') !== null;
const LETTERS = ['A', 'B', 'C', 'D'];
const QUIZ_PROGRESS_STORAGE_KEY = 'quizmaker.activeQuizProgress';
let playState = { quiz: null, current: 0, score: 0, wrong: 0, answered: false, answers: [] };
let studentAlertTimer = null;
let isQuizNavigationLocked = false;
let quizPopstateHandler = null;
let quizBeforeUnloadHandler = null;
let quizKeydownHandler = null;
let skipLogoutConfirmation = false;
let isSubmittingQuiz = false;

function bindStudentLogoutConfirmation() {
    const logoutForm = document.querySelector('form[action="/student/logout"]');
    const exitModal = document.getElementById('student-exit-modal');
    const confirmBtn = document.getElementById('student-exit-confirm-btn');
    const cancelBtn = document.getElementById('student-exit-cancel-btn');
    if (!logoutForm || !exitModal || !confirmBtn || !cancelBtn) return;

    const closeExitModal = function () {
        exitModal.style.display = 'none';
        exitModal.setAttribute('aria-hidden', 'true');
    };

    const openExitModal = function () {
        exitModal.style.display = 'flex';
        exitModal.setAttribute('aria-hidden', 'false');
    };

    logoutForm.addEventListener('submit', function (event) {
        if (skipLogoutConfirmation || !isQuizNavigationLocked) {
            return;
        }
        event.preventDefault();
        openExitModal();
    });

    confirmBtn.addEventListener('click', function () {
        skipLogoutConfirmation = true;
        disableQuizNavigationLock();
        closeExitModal();
        logoutForm.submit();
    });

    cancelBtn.addEventListener('click', closeExitModal);
    exitModal.addEventListener('click', function (event) {
        if (event.target === exitModal) closeExitModal();
    });
}

function showStudentAlert(title, message) {
    const alertBox = document.getElementById('student-alert');
    if (!alertBox) {
        alert((title ? title + ': ' : '') + (message || ''));
        return;
    }

    const titleEl = alertBox.querySelector('.student-alert-title');
    const messageEl = alertBox.querySelector('.student-alert-text');
    titleEl.textContent = title || QuizI18n.t('ui.quiz.gia.completato');
    messageEl.textContent = message || QuizI18n.t('ui.hai.gia.finito.questo.quiz.chiedi.alla');

    alertBox.hidden = false;
    alertBox.classList.add('show');

    if (studentAlertTimer) {
        clearTimeout(studentAlertTimer);
    }
    studentAlertTimer = setTimeout(function() {
        alertBox.classList.remove('show');
        studentAlertTimer = setTimeout(function() {
            alertBox.hidden = true;
        }, 220);
    }, 3200);
}

function enableQuizNavigationLock() {
    if (isQuizNavigationLocked) return;
    isQuizNavigationLocked = true;

    history.pushState({ quizInProgress: true }, '', globalThis.location.href);

    quizPopstateHandler = function () {
        if (!isQuizNavigationLocked) return;
        history.pushState({ quizInProgress: true }, '', globalThis.location.href);
        showStudentAlert(
            QuizI18n.t('js.quiz.in.corso'),
            QuizI18n.t('js.non.puoi.tornare.indietro.mentre.stai.facendo')
        );
    };

    quizBeforeUnloadHandler = function (event) {
        if (!isQuizNavigationLocked) return;
        event.preventDefault();
        event.returnValue = '';
    };

    quizKeydownHandler = function (event) {
        if (!isQuizNavigationLocked) return;
        const isReloadKey = event.key === 'F5' || ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'r');
        if (!isReloadKey) return;
        event.preventDefault();
        showStudentAlert(
            QuizI18n.t('js.quiz.in.corso'),
            QuizI18n.t('js.non.puoi.ricaricare.la.pagina.mentre.stai')
        );
    };

    globalThis.addEventListener('popstate', quizPopstateHandler);
    globalThis.addEventListener('beforeunload', quizBeforeUnloadHandler);
    globalThis.addEventListener('keydown', quizKeydownHandler);
}

function disableQuizNavigationLock() {
    if (!isQuizNavigationLocked) return;
    isQuizNavigationLocked = false;

    if (quizPopstateHandler) {
        globalThis.removeEventListener('popstate', quizPopstateHandler);
        quizPopstateHandler = null;
    }
    if (quizBeforeUnloadHandler) {
        globalThis.removeEventListener('beforeunload', quizBeforeUnloadHandler);
        quizBeforeUnloadHandler = null;
    }
    if (quizKeydownHandler) {
        globalThis.removeEventListener('keydown', quizKeydownHandler);
        quizKeydownHandler = null;
    }
}

function getActiveStudentContext() {
    const student = globalThis.ACTIVE_STUDENT_CONTEXT || {};
    return {
        id: String(student.id || '').trim(),
        name: String(student.name || '').trim()
    };
}

function isStoredProgressForActiveStudent(progress) {
    const activeStudent = getActiveStudentContext();
    const progressStudent = progress?.student || {};
    const storedId = String(progressStudent.id || '').trim();
    const storedName = String(progressStudent.name || '').trim();

    if (!activeStudent.id && !activeStudent.name) return true;
    if (storedId && activeStudent.id) return storedId === activeStudent.id;
    if (storedName && activeStudent.name) return storedName === activeStudent.name;
    return false;
}

function persistQuizProgress() {
    if (isPublicQuiz) return;
    if (!playState?.quiz?.id) return;
    sessionStorage.setItem(QUIZ_PROGRESS_STORAGE_KEY, JSON.stringify({
        student: getActiveStudentContext(),
        quiz: {
            id: playState.quiz.id,
            title: playState.quiz.title,
            emoji: playState.quiz.emoji,
            questions: Array.isArray(playState.quiz.questions) ? playState.quiz.questions : []
        },
        quizId: String(playState.quiz.id),
        current: playState.current,
        score: playState.score,
        wrong: playState.wrong,
        answers: playState.answers
    }));
}

function clearQuizProgress() {
    if (isPublicQuiz) return;
    sessionStorage.removeItem(QUIZ_PROGRESS_STORAGE_KEY);
}

function recomputeScoreFromAnswers() {
    if (!playState?.quiz?.questions) {
        playState.score = 0;
        playState.wrong = 0;
        return;
    }
    let score = 0;
    let wrong = 0;
    for (let i = 0; i < playState.quiz.questions.length; i++) {
        const answerIdx = playState.answers?.[i];
        if (typeof answerIdx !== 'number') continue;
        if (answerIdx === playState.quiz.questions[i].answer) score++;
        else wrong++;
    }
    playState.score = score;
    playState.wrong = wrong;
}

function resumeQuizIfNeeded() {
    if (isPublicQuiz) return false;
    const raw = sessionStorage.getItem(QUIZ_PROGRESS_STORAGE_KEY);
    if (!raw) return false;

    try {
        const progress = JSON.parse(raw);
        if (!isStoredProgressForActiveStudent(progress)) {
            clearQuizProgress();
            return false;
        }
        const quizSnapshot = progress.quiz;
        const quizId = String(progress.quizId || quizSnapshot?.id || '');
        const quizFromPage = globalThis.QUIZ_DATA_BY_ID?.[quizId];
        const quiz = (quizSnapshot && Array.isArray(quizSnapshot.questions) && quizSnapshot.questions.length > 0)
            ? quizSnapshot
            : quizFromPage;
        if (!quiz || !Array.isArray(quiz.questions) || quiz.questions.length === 0) {
            clearQuizProgress();
            return false;
        }

        const pendingSubmission = Number(progress.current) >= quiz.questions.length;
        const maxCurrent = Math.max(0, Math.min(Number(progress.current) || 0, quiz.questions.length - 1));
        playState = {
            quiz: { id: quiz.id, title: quiz.title, emoji: quiz.emoji, questions: quiz.questions },
            current: pendingSubmission ? quiz.questions.length : maxCurrent,
            score: 0,
            wrong: 0,
            answered: false,
            answers: Array.isArray(progress.answers) ? progress.answers : []
        };
        recomputeScoreFromAnswers();
        enableQuizNavigationLock();
        goTo('quiz');
        if (pendingSubmission) renderQuizSubmission(QuizI18n.t('js.le.tue.risposte.sono.conservate.puoi.riprovare'), true);
        else renderPlay();
        return true;
    } catch (error) {
        // Restoring saved progress is optional: discard it if restoration fails so the quiz picker remains usable.
        console.warn('Impossibile ripristinare il quiz salvato nella sessione', error);
        clearQuizProgress();
        return false;
    }
}
globalThis.resumeQuizIfNeeded = resumeQuizIfNeeded;

function startQuizFromCard(el) {
    const id = el.dataset.id;
    if (globalThis.LOCKED_QUIZ_IDS?.has(String(id)) || el.dataset.locked === 'true') {
        void reviewQuiz(id);
        return;
    }

    globalThis.quizCelebration?.unlock();
    const title = el.querySelector('.quiz-pick-name').textContent;
    const emoji = el.querySelector('.quiz-pick-icon').textContent;

    const questionsFromPage = globalThis.QUIZ_DATA_BY_ID?.[id]?.questions;
    if (Array.isArray(questionsFromPage)) {
        startQuiz({ id, title, emoji, questions: questionsFromPage });
        return;
    }

    fetch('/api/quizzes/' + id)
        .then(function(response) {
            if (!response.ok) {
                throw new Error(QuizI18n.t('js.errore.http') + response.status);
            }
            return response.json();
        })
        .then(function(quiz) {
            if (!quiz || !Array.isArray(quiz.questions)) {
                throw new Error(QuizI18n.t('js.quiz.non.valido'));
            }
            startQuiz({
                id: String(quiz.id || id),
                title: quiz.title || title,
                emoji: quiz.emoji || emoji,
                questions: quiz.questions
            });
        })
        .catch(function() {
            showStudentAlert(QuizI18n.t('js.errore.nel.caricamento.del.quiz'), QuizI18n.t('js.riprova.tra.poco.o.avvisa.la.maestra'));
        });
}

globalThis.startQuizFromCard = startQuizFromCard;

async function reviewQuiz(id) {
    try {
        const responses = await Promise.all([
            apiFetch('/api/quizzes/' + id),
            apiFetch('/api/quizzes/' + id + '/review')
        ]);
        if (responses.some(response => !response.ok || response.redirected)) {
            throw new Error(QuizI18n.t('js.impossibile.caricare.le.risposte.consegnate'));
        }
        const [quiz, review] = await Promise.all(responses.map(response => response.json()));
        if (review.obsolete || review.version < quiz.version) {
            const submittedAt = review.submittedAt ? new Date(review.submittedAt).toLocaleString(document.documentElement.lang) : '';
            disableQuizNavigationLock();
            goTo('quiz');
            document.getElementById('play-title').textContent = QuizI18n.t('js.0.versione.precedente' , quiz.title);
            document.getElementById('play-score').textContent = `⭐ ${review.score} / ${review.total}`;
            document.getElementById('play-progress-text').textContent = QuizI18n.t('js.review.version', review.version);
            document.getElementById('play-pct').textContent = '';
            document.getElementById('play-progress-fill').style.width = '0%';
            document.getElementById('play-area').innerHTML = `
                <div class="quiz-card quiz-previous-version">
                    <h2 class="quiz-question">${QuizI18n.t('ui.versione.precedente')}</h2>
                    <div class="quiz-previous-meta">
                        <span class="quiz-previous-score">${QuizI18n.t('js.result.label')} ${escHtml(String(review.score))} / ${escHtml(String(review.total))}</span>
                        ${submittedAt ? `<span class="quiz-previous-date">${escHtml(submittedAt)}</span>` : ''}
                    </div>
                    <div class="quiz-feedback learning">
                        <p>${QuizI18n.t('js.il.quiz.e.stato.modificato.le.vecchie')}</p>
                        <p>${QuizI18n.t('js.per.rifarlo.chiedi.alla.maestra.di.sbloccarlo')}</p>
                    </div>
                </div>
                <button type="button" class="quiz-next" id="review-home">${QuizI18n.t('ui.torna.ai.quiz.2')}</button>`;
            document.getElementById('review-home').onclick = () => goTo('student');
            return;
        }
        let current = 0;
        disableQuizNavigationLock();
        goTo('quiz');
        function renderReview() {
            const q = quiz.questions[current];
            const selected = review.answers?.[current];
            document.getElementById('play-title').textContent = QuizI18n.t('js.0.1.sola.lettura' , quiz.emoji || '', quiz.title);
            document.getElementById('play-score').textContent = `⭐ ${review.score} / ${review.total}`;
            document.getElementById('play-progress-text').textContent = QuizI18n.t('js.domanda.0.di.1' , current + 1, quiz.questions.length);
            const pct = Math.round(((current + 1) / quiz.questions.length) * 100);
            document.getElementById('play-pct').textContent = pct + '%';
            document.getElementById('play-progress-fill').style.width = pct + '%';
            const imageUrl = resolveQuestionImageUrl(q);
            document.getElementById('play-area').innerHTML = `
                <div class="quiz-card">
                    <p>${QuizI18n.t('js.quiz.completato.puoi.rivedere.le.tue.risposte')}</p>
                    <p class="quiz-question">${escHtml(q.text)}</p>
                    ${imageUrl ? `<div class="quiz-media-box"><img src="${escHtml(imageUrl)}" alt="${escHtml(QuizI18n.t('js.immagine.domanda'))}" class="quiz-media-img" loading="lazy" referrerpolicy="no-referrer"></div>` : ''}
                    <div class="quiz-options">${q.options.map((option, index) => `
                        <button type="button" disabled class="quiz-opt${index === q.answer ? ' correct' : index === selected ? ' wrong' : ''}">
                            <span class="ql">${LETTERS[index]}</span> ${escHtml(quizOptionLabel(q, index))}
                            ${index === selected ? QuizI18n.t('js.la.tua.risposta') : ''}
                            ${index === q.answer ? QuizI18n.t('js.risposta.corretta') : ''}
                        </button>`).join('')}
                    </div>
                    ${!Number.isInteger(selected) ? '<p>Non hai risposto a questa domanda.</p>' : ''}
                    ${q.feedback ? `<p>${escHtml(q.feedback)}</p>` : ''}
                </div>
                <button type="button" class="quiz-next" id="review-prev" ${current === 0 ? 'disabled' : ''}>${QuizI18n.t('js.precedente')}</button>
                <button type="button" class="quiz-next" id="review-next" ${current === quiz.questions.length - 1 ? 'disabled' : ''}>${QuizI18n.t('js.successiva')}</button>
                <button type="button" class="quiz-next" id="review-home">${QuizI18n.t('ui.torna.ai.quiz.2')}</button>`;
            document.getElementById('review-prev').onclick = () => { current--; renderReview(); };
            document.getElementById('review-next').onclick = () => { current++; renderReview(); };
            document.getElementById('review-home').onclick = () => goTo('student');
        }
        renderReview();
    } catch (error) {
        console.error('Impossibile caricare la revisione del quiz', error);
        showStudentAlert(QuizI18n.t('js.errore.nel.caricamento.del.quiz'), QuizI18n.t('js.riprova.tra.poco.o.avvisa.la.maestra'));
    }
}


function markQuizCardAsLocked(quizId, obsolete) {
    const quizCard = document.querySelector('.quiz-picker .quiz-pick-item[data-id="' + String(quizId) + '"]');
    if (!quizCard) return;

    quizCard.dataset.locked = 'true';
    quizCard.classList.add('is-locked');
    if (typeof obsolete === 'boolean') {
        quizCard.dataset.obsolete = String(obsolete);
        if (!obsolete) quizCard.querySelector('[data-obsolete-label]')?.remove();
    }
    const isObsolete = quizCard.dataset.obsolete === 'true';
    quizCard.title = isObsolete ? QuizI18n.t('js.versione.precedente.clicca.per.vedere.il.risultato') : QuizI18n.t('js.quiz.completato.clicca.per.rivedere.le.tue');
    const count = quizCard.querySelector('.quiz-pick-count');
    if (count && !count.dataset.reviewLabel) {
        count.textContent += isObsolete ? QuizI18n.t('js.vedi.risultato') : QuizI18n.t('js.rivedi.le.risposte');
        count.dataset.reviewLabel = 'true';
    }

}

function refreshLockedQuizCards() {
    const cards = document.querySelectorAll('.quiz-picker .quiz-pick-item');
    for (const card of cards) {
        if (globalThis.LOCKED_QUIZ_IDS?.has(String(card.dataset.id)) || card.dataset.locked === 'true') {
            markQuizCardAsLocked(card.dataset.id);
        }
    }
}
function bindQuizPickerCards() {
    if (isPublicQuiz) return;
    refreshLockedQuizCards();
    const cards = document.querySelectorAll('.quiz-picker .quiz-pick-item');
    for (const card of cards) {
        card.onclick = function() {
            startQuizFromCard(card);
        };
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', bindQuizPickerCards);
    document.addEventListener('DOMContentLoaded', bindStudentLogoutConfirmation);
} else {
    bindQuizPickerCards();
    bindStudentLogoutConfirmation();
}

function startQuiz(quiz, publicAccess = isPublicQuiz) {
    isPublicQuiz = publicAccess;
    playState = { quiz, current: 0, score: 0, wrong: 0, answered: false, answers: [] };
    enableQuizNavigationLock();
    persistQuizProgress();
    goTo('quiz');
    renderPlay();
}

function renderPlay() {
    recomputeScoreFromAnswers();
    const { quiz, current, score } = playState;
    const total = quiz.questions.length;
    const pct = Math.round((current / total) * 100);

    document.getElementById('play-title').textContent = quiz.emoji + ' ' + quiz.title;
    document.getElementById('play-score').textContent = '⭐ ' + score;
    document.getElementById('play-progress-text').textContent = QuizI18n.t('js.domanda.0.di.1' , current + 1, total);
    document.getElementById('play-pct').textContent = pct + '%';
    document.getElementById('play-progress-fill').style.width = pct + '%';

    if (current >= total) {
        void showResult();
        return;
    }

    const q = quiz.questions[current];
    playState.answered = false;
    const imageUrl = resolveQuestionImageUrl(q);
    const mediaBlock = imageUrl ? `
            <div class="quiz-media-box">
                <img src="${escHtml(imageUrl)}" alt="${escHtml(QuizI18n.t('js.immagine.domanda'))}" class="quiz-media-img" loading="lazy" referrerpolicy="no-referrer">
            </div>
    ` : '';

    document.getElementById('play-area').innerHTML = `
        <div class="quiz-card">
            <span class="quiz-emoji">${escHtml(q.emoji || '❓')}</span>
            <p class="quiz-question">${escHtml(q.text)}</p>
            ${mediaBlock}
            <div class="quiz-options">
                ${q.options.map((opt, i) => `
                    <button class="quiz-opt" data-answer-index="${i}">
                        <span class="ql">${LETTERS[i]}</span>
                        ${escHtml(quizOptionLabel(q, i))}
                    </button>
                `).join('')}
            </div>
            <div id="play-feedback"></div>
        </div>
        <button class="quiz-next" id="play-next" style="display:none">
            ${current < total - 1 ? QuizI18n.t('js.prossima.domanda') : QuizI18n.t('js.conferma.risultato')}
        </button>
    `;

    document.querySelectorAll('.quiz-opt').forEach((button) => {
        button.addEventListener('click', () => {
            pickAnswer(Number(button.dataset.answerIndex));
        });
    });

    document.getElementById('play-next')?.addEventListener('click', nextQuestion);

    const existingAnswer = playState.answers[current];
    if (typeof existingAnswer === 'number') {
        pickAnswer(existingAnswer, true);
    }
}

function resolveQuestionImageUrl(question) {
    if (!question) return '';
    if (question.imageUrl?.trim()) return question.imageUrl.trim();
    if (question.imageId?.trim()) return '/api/quizzes/images/' + question.imageId.trim();
    return '';
}

function pickAnswer(idx, restoring) {
    if (playState.answered) return;
    const q = playState.quiz.questions[playState.current];
    if (typeof idx !== 'number' || idx < 0 || idx >= q.options.length) return;
    if (typeof playState.answers[playState.current] === 'number' && !restoring) {
        return;
    }
    if (!restoring) globalThis.quizCelebration?.unlock();
    playState.answered = true;
    const btns = document.querySelectorAll('.quiz-opt');
    btns.forEach(b => b.disabled = true);
    btns[q.answer].classList.add('correct');
    playState.answers[playState.current] = idx;

    const fb = document.getElementById('play-feedback');
    if (idx === q.answer) {
        recomputeScoreFromAnswers();
        document.getElementById('play-score').textContent = '⭐ ' + playState.score;
        fb.innerHTML = `<div class="quiz-feedback correct">${QuizI18n.t('js.ottimo.lavoro.0' , escHtml(q.feedback) || QuizI18n.t('js.hai.trovato.la.risposta'))}</div>`;
    } else {
        recomputeScoreFromAnswers();
        btns[idx].classList.add('wrong');
        const correctText = quizOptionLabel(q, q.answer);
        fb.innerHTML = `<div class="quiz-feedback learning">${QuizI18n.t('js.bravo.per.averci.provato.scopriamo.insieme.la')} <strong>${escHtml(correctText)}</strong>${QuizI18n.t('js.0.ogni.tentativo.ti.aiuta.a.imparare' , q.feedback ? '. ' + escHtml(q.feedback) : '.')}</div>`;
    }
    persistQuizProgress();
    document.getElementById('play-next').style.display = 'block';
}

function nextQuestion() {
    if (isSubmittingQuiz || playState.current >= playState.quiz.questions.length) return;
    globalThis.quizCelebration?.unlock();
    playState.current++;
    persistQuizProgress();
    if (playState.current >= playState.quiz.questions.length) void showResult();
    else renderPlay();
}

function renderQuizSubmission(message, canRetry = false, needsLogin = false) {
    document.getElementById('play-progress-text').textContent = QuizI18n.t('js.quiz.completed');
    document.getElementById('play-pct').textContent = '100%';
    document.getElementById('play-progress-fill').style.width = '100%';
    document.getElementById('play-area').innerHTML = `
        <div class="quiz-card">
            <h2 class="quiz-question">${QuizI18n.t('js.hai.risposto.a.tutte.le.domande')}</h2>
            <output id="quiz-submission-message" class="quiz-feedback learning badge-editor-note" aria-live="polite" aria-atomic="true"></output>
            <a id="quiz-submission-login" class="public-link badge-editor-note" href="/student/login" hidden>${QuizI18n.t('js.accedi.di.nuovo')}</a>
        </div>
        <button type="button" class="quiz-next" id="quiz-submit-retry" aria-describedby="quiz-submission-message"></button>`;
    document.getElementById('quiz-submission-message').textContent = message;
    const retry = document.getElementById('quiz-submit-retry');
    retry.textContent = canRetry ? QuizI18n.t('js.submit.retry') : QuizI18n.t('js.consegna.in.corso');
    retry.disabled = !canRetry;
    retry.addEventListener('click', () => {
        globalThis.quizCelebration?.unlock();
        void showResult();
    });
    const login = document.getElementById('quiz-submission-login');
    login.hidden = !needsLogin;
    login.addEventListener('click', disableQuizNavigationLock);
    if (canRetry) (needsLogin ? login : retry).focus({ preventScroll: true });
}

function validateSubmissionResponse(response) {
    if (response.redirected || response.status === 401 || response.status === 403) {
        const error = new Error(QuizI18n.t('js.la.sessione.non.e.piu.valida.accedi'));
        error.needsLogin = true;
        throw error;
    }
    if (response.status === 413) throw new Error(QuizI18n.t('js.la.consegna.e.troppo.grande.avvisa.la'));
    if (response.status === 408 || response.status === 504) throw new Error(QuizI18n.t('js.il.server.impiega.troppo.tempo.a.rispondere'));
    if (response.status === 429) throw new Error(QuizI18n.t('js.troppe.richieste.ravvicinate.aspetta.un.momento.e'));
    if (response.status >= 500) throw new Error(QuizI18n.t('js.il.server.non.e.disponibile.al.momento'));

    const contentType = (response.headers.get('Content-Type') || '').toLowerCase();
    if (!contentType.includes('application/json') && !contentType.includes('+json')) {
        throw new Error(QuizI18n.t('js.il.server.ha.restituito.una.risposta.non'));
    }
}

async function recoverSavedSubmission(quiz, answers, signal) {
    // A lost response may hide an already committed submission. Confirm it without creating a new attempt.
    const response = await apiFetch('/api/quizzes/' + quiz.id + '/review', { signal });
    if (!response.ok || response.redirected) return null;
    const review = await response.json();
    if (!review.obsolete && Array.isArray(review.answers)
            && JSON.stringify(review.answers) === JSON.stringify(answers)) {
        return { score: review.score, total: review.total, newBadges: [] };
    }
    return null;
}

async function readSubmissionResponse(response, quiz, answers, signal) {
    validateSubmissionResponse(response);
    const payload = await response.json();
    if (response.ok) return payload;
    if (response.status === 400) {
        const saved = await recoverSavedSubmission(quiz, answers, signal);
        if (saved) return saved;
    }
    throw new Error(typeof payload?.message === 'string' ? payload.message : QuizI18n.t('js.non.e.stato.possibile.salvare.la.consegna'));
}

function validateSubmissionResult(payload) {
    if (!Number.isInteger(payload?.score) || !Number.isInteger(payload?.total)
            || payload.total <= 0 || payload.score < 0 || payload.score > payload.total) {
        throw new Error(QuizI18n.t('js.il.server.ha.restituito.un.risultato.non'));
    }
}

function getSubmissionErrorMessage(error) {
    if (error.name === 'AbortError') return QuizI18n.t('js.la.consegna.impiega.troppo.tempo.riprova.tra');
    if (error instanceof TypeError) return QuizI18n.t('js.connessione.non.disponibile.controlla.la.rete.e');
    if (error instanceof SyntaxError) return QuizI18n.t('js.il.server.ha.restituito.una.risposta.non');
    return error.message || QuizI18n.t('js.non.e.stato.possibile.confermare.la.consegna');
}

function renderEarnedBadges(newBadges) {
    const badgeArea = document.getElementById('res-badges');
    if (!badgeArea) return;
    badgeArea.replaceChildren();
    badgeArea.hidden = newBadges.length === 0;
    if (newBadges.length === 0) return;

    const title = document.createElement('h2');
    title.textContent = newBadges.length === 1 ? QuizI18n.t('js.hai.guadagnato.un.badge') : QuizI18n.t('js.hai.guadagnato.nuovi.badge');
    badgeArea.appendChild(title);
    const list = document.createElement('ul');
    list.className = 'new-badges-list';
    for (const badge of newBadges) {
        const item = document.createElement('li');
        item.textContent = `${badge.emoji} ${badge.name}`;
        item.title = badge.description;
        list.appendChild(item);
    }
    badgeArea.appendChild(list);
}

function renderQuizResult(quiz, payload) {
    const { score, total } = payload;
    const pct = score / total;
    let emoji, title, stars;
    if (pct === 1)       { emoji = '🏆'; title = QuizI18n.t('js.ottimo.lavoro.tutte.corrette'); stars = '⭐⭐⭐⭐⭐'; }
    else if (pct >= 0.8) { emoji = '🎉'; title = QuizI18n.t('js.fantastico.ottimo.lavoro'); stars = '⭐⭐⭐⭐'; }
    else if (pct >= 0.6) { emoji = '😊'; title = QuizI18n.t('js.bravo.hai.fatto.bene'); stars = '⭐⭐⭐'; }
    else if (pct >= 0.4) { emoji = '🌱'; title = QuizI18n.t('js.bravo.per.il.tuo.impegno'); stars = '⭐⭐'; }
    else                 { emoji = '💪'; title = QuizI18n.t('js.hai.affrontato.una.nuova.sfida.bravo'); stars = '⭐'; }

    document.getElementById('res-emoji').textContent = emoji;
    document.getElementById('res-title').textContent = title;
    document.getElementById('res-sub').textContent = QuizI18n.t('js.completed.prefix') + quiz.title + QuizI18n.t('js.completed.encouragement');
    document.getElementById('res-score').innerHTML = score + '<span> / ' + total + '</span>';
    document.getElementById('res-stars').textContent = stars;
    document.getElementById('res-pills').innerHTML = `
        <span class="rpill rpill-ok">${QuizI18n.t('js.0.corrette' , score)}</span>
        <span class="rpill rpill-learn">${QuizI18n.t('js.0.da.scoprire.insieme' , total - score)}</span>
    `;
    renderEarnedBadges(Array.isArray(payload.newBadges) ? payload.newBadges : []);
    goTo('result');
    globalThis.quizCelebration?.play();
}

async function showResult() {
    if (isPublicQuiz) {
        recomputeScoreFromAnswers();
        disableQuizNavigationLock();
        renderQuizResult(playState.quiz, { score: playState.score, total: playState.quiz.questions.length, newBadges: [] });
        return;
    }
    if (isSubmittingQuiz) return;
    isSubmittingQuiz = true;
    const { quiz, answers } = playState;
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 30000);
    renderQuizSubmission(QuizI18n.t('js.sto.consegnando.le.tue.risposte'));
    let payload;

    try {
        const res = await apiFetch('/api/quizzes/' + quiz.id + '/submit', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ answers }),
            signal: controller.signal
        });
        payload = await readSubmissionResponse(res, quiz, answers, controller.signal);
        validateSubmissionResult(payload);
        if (globalThis.LOCKED_QUIZ_IDS) {
            globalThis.LOCKED_QUIZ_IDS.add(String(quiz.id));
        }
        markQuizCardAsLocked(quiz.id, false);
    } catch (error) {
        console.warn('Impossibile confermare la consegna del quiz', error);
        const message = getSubmissionErrorMessage(error);
        renderQuizSubmission(message + QuizI18n.t('js.le.tue.risposte.sono.conservate'), true, error.needsLogin);
        return;
    } finally {
        clearTimeout(timeout);
        isSubmittingQuiz = false;
    }

    clearQuizProgress();
    disableQuizNavigationLock();
    renderQuizResult(quiz, payload);
}
