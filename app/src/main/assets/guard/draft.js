/* GPT6Web: insertion dans le brouillon uniquement, sans envoi et sans API interne. */
(() => {
    'use strict';
    function findEditor() {
        const selectors = [
            '[data-composer-markdown][contenteditable="true"]',
            '[role="textbox"][contenteditable="true"][aria-label="Demander à ChatGPT"]',
            '[contenteditable="true"][data-testid="composer-input"]',
            'textarea[data-testid="composer-input"]',
            '[role="textbox"][contenteditable="true"]'
        ];
        for (const selector of selectors) {
            for (const editor of document.querySelectorAll(selector)) {
                if (editor.getClientRects().length && editor.getAttribute('aria-disabled') !== 'true')
                    return editor;
            }
        }
        return null;
    }

    function insertDraft(input) {
        if (typeof input !== 'string' || input.length === 0)
            return {ok:false, code:'texte_vide'};
        const editor = findEditor();
        if (!editor) return {ok:false, code:'editeur_introuvable'};
        const text = input.replace(/\r\n?/g, '\n');

        if (editor instanceof HTMLTextAreaElement) {
            const previous = editor.value;
            const insertion = previous.trim() ? '\n' + text : text;
            editor.focus();
            editor.setRangeText(insertion, previous.length, previous.length, 'end');
            editor.dispatchEvent(new InputEvent('input', {
                bubbles:true, inputType:'insertText', data:insertion
            }));
            return {ok:editor.value.length > previous.length, code:'brouillon_prepare'};
        }

        if (editor.getAttribute('contenteditable') !== 'true')
            return {ok:false, code:'editeur_non_modifiable'};

        const previous = editor.innerText || editor.textContent || '';
        const insertion = previous.trim() ? '\n' + text : text;
        editor.focus({preventScroll:true});

        const selection = document.getSelection();
        if (!selection) return {ok:false, code:'selection_indisponible'};
        const range = document.createRange();
        range.selectNodeContents(editor);
        range.collapse(false);
        selection.removeAllRanges();
        selection.addRange(range);

        const accepted = document.execCommand('insertText', false, insertion);
        const after = editor.innerText || editor.textContent || '';
        if (!accepted || after.length <= previous.length)
            return {ok:false, code:'insertion_non_confirmee'};
        return {ok:true, code:'brouillon_prepare'};
    }

    globalThis.GPT6Draft = Object.freeze({insertDraft});
})();