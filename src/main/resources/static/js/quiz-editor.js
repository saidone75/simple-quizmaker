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

const EDITOR_LETTERS = ['A', 'B', 'C', 'D'];
const EDITOR_EMOJIS = ['❓', '🦕', '🔥', '🌍', '🎨', '📚', '🧪', '🧠', '🏆', '🌟', '🦴', '🌿'];
const IMAGE_UPLOAD_ENABLED = document.querySelector('meta[name="quizmaker-image-upload-enabled"]')?.content === 'true';
let currentQuestions = [];
let quizId = null;
let quizFormat = '4';
let editorEventBindingsInitialized = false;

function isQuizEditorReadOnly() {
    return document.getElementById('quiz-editor-data')?.dataset.published === 'true';
}

function initEditor(id, questionsJson) {
    quizId = id;
    if (questionsJson) {
        try {
            currentQuestions = Array.isArray(questionsJson)
                ? questionsJson
                : JSON.parse(questionsJson);
        } catch (e) {
            console.error('Errore parsing domande:', e);
            currentQuestions = [emptyQuestion()];
        }
    } else {
        currentQuestions = [emptyQuestion()];
    }
    if (currentQuestions.length > 0) {
        const first = currentQuestions[0];
        quizFormat = first.type === 'TRUE_FALSE' ? 'true-false' : String(first.options.length);
    }
    const formatInput = document.getElementById('quiz-format-input');
    if (formatInput) {
        formatInput.value = quizFormat;
        formatInput.addEventListener('change', () => changeQuizFormat(formatInput.value));
    }
    renderQuestions();
}

function changeQuizFormat(format) {
    if (!['2', '3', '4', 'true-false'].includes(format)) return;
    quizFormat = format;
    currentQuestions.forEach(q => {
        q.type = format === 'true-false' ? 'TRUE_FALSE' : 'MULTIPLE_CHOICE';
        q.options = format === 'true-false'
            ? ['Vero', 'Falso']
            : Array.from({length: Number(format)}, (_, index) => q.options[index] || '');
        if (!Number.isInteger(q.answer) || q.answer >= q.options.length || q.answer < 0) q.answer = 0;
    });
    renderQuestions();
}

function emptyQuestion() {
    return {
        text: '',
        emoji: EDITOR_EMOJIS[currentQuestions.length % EDITOR_EMOJIS.length] || '❓',
        imageUrl: '',
        imageId: '',
        type: quizFormat === 'true-false' ? 'TRUE_FALSE' : 'MULTIPLE_CHOICE',
        options: quizFormat === 'true-false' ? ['Vero', 'Falso'] : new Array(Number(quizFormat)).fill(''),
        answer: 0,
        feedback: ''
    };
}

function updateBadge() {
    const badge = document.getElementById('q-count-badge');
    if (badge) {
        badge.textContent = QuizI18n.t(currentQuestions.length === 1 ? 'js.question.count.one' : 'js.question.count.many', currentQuestions.length);
    }
}

function addQuestion() {
    currentQuestions.push(emptyQuestion());
    renderQuestions();
    setTimeout(() => {
        const cards = document.querySelectorAll('.q-card');
        if (cards.length > 0) {
            cards[cards.length - 1].scrollIntoView({behavior: 'smooth', block: 'start'});
            toggleCard(currentQuestions.length - 1);
        }
    }, 50);
}

function deleteQuestion(idx) {
    if (currentQuestions.length <= 1) return;
    currentQuestions.splice(idx, 1);
    renderQuestions();
}

function toggleCard(idx) {
    const body = document.getElementById('qbody-' + idx);
    const toggle = document.getElementById('qtoggle-' + idx);
    if (!body || !toggle) return;
    const isOpen = body.classList.contains('open');
    document.querySelectorAll('.q-card-body').forEach(b => b.classList.remove('open'));
    document.querySelectorAll('.q-toggle').forEach(t => t.classList.remove('open'));
    if (!isOpen) {
        body.classList.add('open');
        toggle.classList.add('open');
    }
}

function setCorrect(qIdx, optIdx) {
    if (isQuizEditorReadOnly()) return;
    currentQuestions[qIdx].answer = optIdx;
    renderQuestions();
    setTimeout(() => {
        const body = document.getElementById('qbody-' + qIdx);
        const toggle = document.getElementById('qtoggle-' + qIdx);
        if (body) body.classList.add('open');
        if (toggle) toggle.classList.add('open');
    }, 10);
}

function syncField(qIdx, field, value) {
    currentQuestions[qIdx][field] = value;
    if (field === 'imageUrl') {
        currentQuestions[qIdx].imageId = '';
        updateQuestionImagePreview(qIdx);
    }
    if (field === 'text') {
        const preview = document.getElementById('qpreview-' + qIdx);
        if (preview) {
            preview.textContent = value || QuizI18n.t('js.domanda.senza.testo');
            preview.className = 'q-preview' + (value ? '' : ' empty');
        }
    }
}

function syncOption(qIdx, optIdx, value) {
    currentQuestions[qIdx].options[optIdx] = value;
}

function renderQuestions() {
    updateBadge();
    const list = document.getElementById('questions-list');
    if (!list) return;

    list.innerHTML = currentQuestions.map((q, i) => `
        <div class="q-card" id="qcard-${i}">
            <div class="q-card-header" data-action="toggle-card" data-question-index="${i}">
                <div class="q-num">${i + 1}</div>
                <div class="q-preview${q.text ? '' : ' empty'}" id="qpreview-${i}">${escHtml(q.text) || QuizI18n.t('js.domanda.senza.testo')}</div>
                <div class="q-toggle" id="qtoggle-${i}">▼</div>
                <button class="q-delete" data-action="delete-question" data-question-index="${i}" title="${escHtml(QuizI18n.t('ui.elimina.2'))}">✕</button>
            </div>
            <div class="q-card-body" id="qbody-${i}">
                <div class="q-row">
                    <label class="q-row-label" for="question-text-${i}">${QuizI18n.t('js.testo.della.domanda')}</label>
                    <input id="question-text-${i}" type="text" class="input-field" placeholder="${escHtml(QuizI18n.t('js.scrivi.la.domanda'))}"
                           value="${escHtml(q.text)}"
                           data-action="sync-field"
                           data-question-index="${i}"
                           data-field="text">
                </div>
                <div class="q-row">
                    <label class="q-row-label" for="question-emoji-${i}">${QuizI18n.t('js.emoji.opzionale')}</label>
                    <input id="question-emoji-${i}" type="text" class="input-field" placeholder="❓"
                           value="${escHtml(q.emoji)}" maxlength="4" style="width:72px"
                           data-action="sync-field"
                           data-question-index="${i}"
                           data-field="emoji">
                </div>
                ${IMAGE_UPLOAD_ENABLED ? `
                    <div class="q-row">
                        <label class="q-row-label" for="question-imageUrl-${i}">${QuizI18n.t('js.immagine.domanda.incolla.un.url.oppure.carica')}</label>
                        <input id="question-imageUrl-${i}" type="url" class="input-field" placeholder="https://..."
                               value="${escHtml(q.imageUrl || '')}"
                               data-action="sync-field"
                               data-question-index="${i}"
                               data-field="imageUrl">
                        <div style="display:flex;gap:8px;margin-top:8px;margin-bottom:10px;flex-wrap:wrap;align-items:center;">
                            <input type="file" class="input-field" id="image-file-${i}" accept="image/*" style="display:none">
                            <label for="image-file-${i}" class="btn-add-question" style="width:auto;padding:10px 14px;border-style:solid;">
                                ${QuizI18n.t('js.carica.immagine')}
                            </label>
                        </div>
                        <div class="quiz-media-box quiz-media-box-editor" id="qimage-preview-${i}" style="${q.imageUrl ? '' : 'display:none;'}">
                            <button type="button"
                                    class="qimage-remove-btn"
                                    title="${escHtml(QuizI18n.t('js.rimuovi.anteprima'))}"
                                    aria-label="${escHtml(QuizI18n.t('js.rimuovi.anteprima.immagine'))}"
                                    data-action="remove-image-preview"
                                    data-question-index="${i}">✕</button>
                            <img
                                id="qimage-preview-img-${i}"
                                class="quiz-media-img"
                                src="${escHtml(q.imageUrl || '')}"
                                alt="${escHtml(QuizI18n.t('js.anteprima.immagine.domanda.0' , i + 1))}">
                        </div>
                        <div class="correct-hint" id="qimage-preview-empty-${i}" style="${q.imageUrl ? 'display:none;' : ''}" />
                    </div>
                ` : ''}
                <div class="q-row">
                    <div class="q-row-label">${QuizI18n.t('js.risposte.clicca.la.lettera.per.segnare.quella')}</div>
                    <div class="options-editor">
                        ${q.options.map((opt, j) => `
                            <div class="option-row">
                                <div class="option-letter${q.answer === j ? ' correct' : ''}"
                                     data-action="set-correct"
                                     data-question-index="${i}"
                                     data-option-index="${j}"
                                     title="${escHtml(QuizI18n.t('js.segna.come.corretta'))}">${EDITOR_LETTERS[j]}</div>
                                <input type="text" class="input-field" ${quizFormat === 'true-false' ? 'readonly' : ''}
                                       aria-label="${escHtml(QuizI18n.t('js.answer.letter', EDITOR_LETTERS[j]))}"
                                       placeholder="${escHtml(QuizI18n.t('js.answer.letter', EDITOR_LETTERS[j]))}..."
                                       value="${escHtml(quizOptionLabel(q, j))}"
                                       data-action="sync-option"
                                       data-question-index="${i}"
                                       data-option-index="${j}">
                            </div>
                        `).join('')}
                    </div>
                    <div class="correct-hint">${QuizI18n.t('js.risposta.corretta.2')} <span>${quizFormat === 'true-false' ? escHtml(quizOptionLabel(q, q.answer)) : EDITOR_LETTERS[q.answer]}</span> ${QuizI18n.t('js.clicca.una.lettera.per.cambiarla')}</div>
                </div>
                <div class="q-row">
                    <label class="q-row-label" for="question-feedback-${i}">${QuizI18n.t('js.spiegazione.mostrata.dopo.la.risposta')}</label>
                    <input id="question-feedback-${i}" type="text" class="input-field"
                           placeholder="${escHtml(QuizI18n.t('js.explanation.example'))}"
                           value="${escHtml(q.feedback)}"
                           data-action="sync-field"
                           data-question-index="${i}"
                           data-field="feedback">
                </div>
            </div>
        </div>
    `).join('');

    initializeEditorListEvents(list);

    if (IMAGE_UPLOAD_ENABLED) {
        currentQuestions.forEach((question, index) => {
            if (question.imageUrl) {
                updateQuestionImagePreview(index);
            }
        });
    }
}

function initializeEditorListEvents(list) {
    if (editorEventBindingsInitialized) return;

    list.addEventListener('click', (event) => {
        const target = event.target;
        if (!(target instanceof Element)) return;

        const deleteButton = target.closest('[data-action="delete-question"]');
        if (deleteButton) {
            event.stopPropagation();
            deleteQuestion(Number(deleteButton.dataset.questionIndex));
            return;
        }

        const removeImageButton = target.closest('[data-action="remove-image-preview"]');
        if (removeImageButton) {
            removeQuestionImagePreview(Number(removeImageButton.dataset.questionIndex));
            return;
        }

        const setCorrectButton = target.closest('[data-action="set-correct"]');
        if (setCorrectButton) {
            setCorrect(Number(setCorrectButton.dataset.questionIndex), Number(setCorrectButton.dataset.optionIndex));
            return;
        }

        const header = target.closest('[data-action="toggle-card"]');
        if (header) {
            toggleCard(Number(header.dataset.questionIndex));
        }
    });

    list.addEventListener('input', (event) => {
        const target = event.target;
        if (!(target instanceof HTMLInputElement)) return;

        if (target.dataset.action === 'sync-field') {
            syncField(Number(target.dataset.questionIndex), target.dataset.field, target.value);
            return;
        }
        if (target.dataset.action === 'sync-option') {
            syncOption(Number(target.dataset.questionIndex), Number(target.dataset.optionIndex), target.value);
        }
    });

    if (IMAGE_UPLOAD_ENABLED) {
        list.addEventListener('change', async (event) => {
            const target = event.target;
            if (!(target instanceof HTMLInputElement)) return;
            if (target.type !== 'file' || !target.id.startsWith('image-file-')) return;

            const qIdx = Number(target.id.replace('image-file-', ''));
            const selectedFile = target.files?.[0];
            if (selectedFile) {
                await uploadQuestionImage(qIdx);
            }
        });
    }

    editorEventBindingsInitialized = true;
}

function removeQuestionImagePreview(qIdx) {
    const question = currentQuestions[qIdx];
    if (!question) return;

    question.imageUrl = '';
    question.imageId = '';

    const imageUrlInput = document.querySelector(`input[data-action="sync-field"][data-question-index="${qIdx}"][data-field="imageUrl"]`);
    if (imageUrlInput) {
        imageUrlInput.value = '';
    }

    updateQuestionImagePreview(qIdx);
    showToast(QuizI18n.t('js.immagine.rimossa.dalla.bozza.salva.il.quiz'));
}

function updateQuestionImagePreview(qIdx) {
    const wrapper = document.getElementById('qimage-preview-' + qIdx);
    const image = document.getElementById('qimage-preview-img-' + qIdx);
    const emptyState = document.getElementById('qimage-preview-empty-' + qIdx);
    if (!wrapper || !image || !emptyState) return;

    const imageUrl = (currentQuestions[qIdx].imageUrl || '').trim();
    if (!imageUrl) {
        wrapper.style.display = 'none';
        image.removeAttribute('src');
        image.style.display = 'block';
        emptyState.style.display = 'block';
        return;
    }

    wrapper.style.display = 'flex';
    emptyState.style.display = 'none';
    image.style.display = 'block';
    image.src = imageUrl;

    image.onload = () => {
        image.style.display = 'block';
        emptyState.style.display = 'none';
    };
    image.onerror = () => {
        image.style.display = 'none';
        emptyState.style.display = 'block';
    };
}

async function uploadQuestionImage(qIdx) {
    const fileInput = document.getElementById('image-file-' + qIdx);
    if (!fileInput?.files || fileInput.files.length === 0) {
        showValidation(QuizI18n.t('js.seleziona.un.file.immagine.da.caricare'));
        return;
    }

    const payload = new FormData();
    payload.append('file', fileInput.files[0]);

    showLoading(QuizI18n.t('js.caricamento.immagine.in.corso'));
    try {
        const response = await apiFetch('/api/quizzes/images', {
            method: 'POST',
            body: payload
        });
        if (!response.ok) {
            throw new Error(await response.text() || QuizI18n.t('js.errore.durante.il.caricamento.immagine'));
        }
        const data = await response.json();
        currentQuestions[qIdx].imageId = data.id || '';
        currentQuestions[qIdx].imageUrl = data.url || '';
        showToast(QuizI18n.t('js.immagine.caricata.con.successo'));
        renderQuestions();
        setTimeout(() => {
            const body = document.getElementById('qbody-' + qIdx);
            const toggle = document.getElementById('qtoggle-' + qIdx);
            if (body) body.classList.add('open');
            if (toggle) toggle.classList.add('open');
        }, 10);
    } catch (error) {
        showValidation(error.message || QuizI18n.t('js.errore.durante.il.caricamento.immagine'));
    } finally {
        hideLoading();
    }
}

async function saveQuiz() {
    if (isQuizEditorReadOnly()) {
        showValidation(QuizI18n.t('js.spubblica.il.quiz.dalla.dashboard.prima.di'));
        return;
    }
    const title = document.getElementById('quiz-title-input').value.trim();
    const emoji = document.getElementById('quiz-emoji-input').value.trim() || '❓';
    const msgEl = document.getElementById('validation-msg');

    if (!title) {
        showValidation(QuizI18n.t('js.inserisci.un.nome.per.il.quiz'));
        return;
    }

    const optionCount = quizFormat === 'true-false' ? 2 : Number(quizFormat);
    const invalidIndex = currentQuestions.findIndex(q => !q.text.trim()
        || q.options.length !== optionCount || q.options.some(option => !option.trim())
        || !Number.isInteger(q.answer) || q.answer < 0 || q.answer >= optionCount);
    if (currentQuestions.length === 0 || invalidIndex !== -1) {
        showValidation(QuizI18n.t('js.completa.il.testo.e.tutte.le.0' , optionCount, invalidIndex + 1 || 1));
        return;
    }

    const finalQuestions = currentQuestions.map(q => ({
        ...q,
        type: quizFormat === 'true-false' ? 'TRUE_FALSE' : 'MULTIPLE_CHOICE',
        options: q.options.map(option => option.trim())
    }));

    msgEl.style.display = 'none';
    showLoading(quizId ? QuizI18n.t('js.salvataggio.modifiche') : QuizI18n.t('js.salvataggio.in.corso'));

    try {
        const badges = globalThis.readQuizBadges();
        const url = quizId ? '/api/quizzes/' + quizId : '/api/quizzes';
        const method = quizId ? 'PUT' : 'POST';

        const res = await apiFetch(url, {
            method,
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({
                title,
                emoji,
                badges,
                questions: finalQuestions
            })
        });

        if (!res.ok) {
            const err = await res.json();
            throw new Error(err.message || QuizI18n.t('js.errore.server'));
        }

        hideLoading();
        showToast(quizId ? QuizI18n.t('js.quiz.aggiornato') : QuizI18n.t('js.quiz.salvato'));
        setTimeout(() => {
            globalThis.location.href = '/teacher';
        }, 1000);

    } catch (e) {
        hideLoading();
        showValidation(QuizI18n.t('js.error.prefix') + e.message);
    }
}

function showValidation(text) {
    const msg = document.getElementById('validation-msg');
    if (msg) {
        msg.textContent = text;
        msg.style.display = 'block';
    }
}


function applyGeneratedQuiz(quiz) {
    document.getElementById('quiz-title-input').value = quiz.title || QuizI18n.t('js.ai.quiz.default');
    document.getElementById('quiz-emoji-input').value = quiz.emoji || '🤖';
    currentQuestions = (quiz.questions || []).map((q, idx) => ({
        type: q.type || 'MULTIPLE_CHOICE',
        text: q.text || '',
        emoji: q.emoji || EDITOR_EMOJIS[idx % EDITOR_EMOJIS.length],
        imageUrl: q.imageUrl || '',
        options: Array.isArray(q.options) ? q.options.slice(0, 4) : ['', '', '', ''],
        answer: Number.isInteger(q.answer) ? q.answer : 0,
        feedback: q.feedback || ''
    }));
    if (currentQuestions.length === 0) {
        currentQuestions = [emptyQuestion()];
    }
    renderQuestions();
}

async function generateQuizWithAi() {
    const msgEl = document.getElementById('ai-generation-msg');
    const topic = document.getElementById('ai-topic-input').value.trim();
    const fileInput = document.getElementById('ai-file-input');
    const file = fileInput.files?.[0];
    const numberOfQuestions = document.getElementById('ai-number-input').value;
    const difficulty = document.getElementById('ai-difficulty-input').value;
    const tone = document.getElementById('ai-tone-input').value;
    const includeAiImages = document.getElementById('ai-include-images-input')?.checked === true;

    if (!topic && !file) {
        msgEl.textContent = QuizI18n.t('js.inserisci.un.argomento.o.carica.un.file');
        msgEl.style.display = 'block';
        return;
    }

    const formData = new FormData();
    formData.append('topic', topic || QuizI18n.t('js.usa.solo.il.documento.allegato.come.fonte'));
    formData.append('numberOfQuestions', numberOfQuestions);
    formData.append('difficulty', difficulty);
    formData.append('tone', tone);
    formData.append('questionType', quizFormat === 'true-false' ? 'TRUE_FALSE' : 'MULTIPLE_CHOICE');
    formData.append('numberOfOptions', quizFormat === 'true-false' ? '2' : quizFormat);
    formData.append('includeAiImages', includeAiImages ? 'true' : 'false');
    if (file) {
        formData.append('file', file);
    }

    msgEl.style.display = 'none';
    const formatInput = document.getElementById('quiz-format-input');
    formatInput.disabled = true;
    showLoading(QuizI18n.t('js.generazione.quiz.con.ai.in.corso'));

    try {
        const res = await apiFetch('/api/quizzes/generate', {
            method: 'POST',
            body: formData
        });

        if (res.status === 413) {
            throw new Error(QuizI18n.t('js.l.allegato.supera.la.dimensione.massima.consentita'));
        }
        if (res.redirected && new URL(res.url).pathname === '/teacher/login') {
            throw new Error(QuizI18n.t('js.la.sessione.e.scaduta.accedi.di.nuovo'));
        }
        if (res.status === 504) {
            throw new Error(QuizI18n.t('js.la.generazione.ha.impiegato.troppo.tempo.riprova'));
        }

        let payload;
        try {
            payload = await res.json();
        } catch {
            throw new Error(res.ok
                ? QuizI18n.t('js.il.server.ha.restituito.una.risposta.non')
                : QuizI18n.t('js.il.server.non.ha.completato.la.richiesta' , res.status));
        }
        if (!res.ok) {
            throw new Error(payload?.message || QuizI18n.t('js.errore.durante.la.generazione.ai'));
        }

        applyGeneratedQuiz(payload);
        hideLoading();
        showToast(QuizI18n.t('js.quiz.generato.controlla.e.salva'));
    } catch (e) {
        hideLoading();
        msgEl.textContent = QuizI18n.t('js.errore.ai') + e.message;
        msgEl.style.display = 'block';
    } finally {
        formatInput.disabled = false;
    }
}
