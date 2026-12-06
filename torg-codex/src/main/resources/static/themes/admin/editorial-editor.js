/*
 * Torg Codex editorial Markdown editor (ADR-026).
 * Enhances the native source textarea with a locally served EasyMDE toolbar for headings, emphasis, lists and
 * ordinary links, plus owner and non-owner DRM conditions for the eligible publication chosen beside the editor and
 * guided Codex links to records found by a server-side search. All of them only insert ordinary source text; the
 * textarea stays the form field, so without this script the native form keeps working.
 * EasyMDE's client-side preview, autosave, spell-check dictionaries and remote icon fonts are disabled; the only
 * preview is the server-rendered "Simulated reader" fragment. Its ownership switches re-request the preview and are
 * kept by the server-rendered swap; stale preview responses are dropped, and refused previews show their reason.
 */
(function () {
    'use strict';

    if (typeof window.EasyMDE !== 'function') {
        return;
    }

    var generation = 0;
    var dirty = false;

    var SEARCH_DELAY = 250;

    function tools(element) {
        var field = element && element.closest ? element.closest('.editorial-markdown') : null;
        return field ? field.querySelector('[data-markup-tools]') : null;
    }

    function condition(editor, negated) {
        var panel = tools(editor.element);
        var select = panel ? panel.querySelector('[data-marker-publication]') : null;
        if (!select || !select.value) {
            return;
        }
        var cm = editor.codemirror;
        var selected = cm.getSelection();
        cm.replaceSelection('<IF:' + (negated ? '!' : '') + select.value + '>' + selected + '</IF>');
        if (!selected) {
            var cursor = cm.getCursor();
            cm.setCursor({ line: cursor.line, ch: cursor.ch - '</IF>'.length });
        }
        cm.focus();
    }

    function linkPicker(editor) {
        var panel = tools(editor.element);
        var picker = panel ? panel.querySelector('[data-link-picker]') : null;
        if (picker) {
            picker.hidden = !picker.hidden;
            if (!picker.hidden) {
                picker.querySelector('[data-link-search]').focus();
            }
        }
    }

    function toolbar(textarea) {
        var E = window.EasyMDE;
        var panel = tools(textarea);
        var items = [
            { name: 'heading', action: E.toggleHeading2, className: 'bi bi-type-h2', title: 'Heading' },
            { name: 'bold', action: E.toggleBold, className: 'bi bi-type-bold', title: 'Bold' },
            { name: 'italic', action: E.toggleItalic, className: 'bi bi-type-italic', title: 'Italic' },
            '|',
            { name: 'unordered-list', action: E.toggleUnorderedList, className: 'bi bi-list-ul', title: 'Bulleted list' },
            { name: 'ordered-list', action: E.toggleOrderedList, className: 'bi bi-list-ol', title: 'Numbered list' },
            '|',
            { name: 'link', action: E.drawLink, className: 'bi bi-link-45deg', title: 'Link' }
        ];
        if (panel && panel.querySelector('[data-marker-publication]')) {
            items.push('|',
                { name: 'owner-condition', action: function (editor) { condition(editor, false); },
                    className: 'bi bi-unlock', title: 'Passage for owners of the chosen publication' },
                { name: 'non-owner-condition', action: function (editor) { condition(editor, true); },
                    className: 'bi bi-lock', title: 'Passage for readers without the chosen publication' });
        }
        if (panel && panel.querySelector('[data-link-picker]')) {
            items.push({ name: 'codex-link', action: linkPicker, className: 'bi bi-journal-bookmark',
                title: 'Codex link to an entry' });
        }
        return items;
    }

    function stale() {
        var preview = document.getElementById('editorial-preview');
        if (preview && preview.querySelector('.editorial-preview-card')) {
            preview.classList.add('editorial-preview-stale');
        }
    }

    function changed(event) {
        if (event && event.target && event.target.closest && event.target.closest('[data-markup-tools]')) {
            return;
        }
        dirty = true;
        generation += 1;
        stale();
    }

    function searchLinks(picker) {
        var results = picker.querySelector('[data-link-results]');
        var area = picker.querySelector('[data-link-area]').value;
        var query = picker.querySelector('[data-link-search]').value;
        if (window.htmx && results) {
            window.htmx.ajax('GET', '/admin/catalog/' + encodeURIComponent(area) + '/links?q='
                + encodeURIComponent(query), { target: results, swap: 'innerHTML' });
        }
    }

    document.querySelectorAll('textarea[data-markdown-editor]').forEach(function (textarea) {
        var editor = new window.EasyMDE({
            element: textarea,
            forceSync: true,
            autoDownloadFontAwesome: false,
            spellChecker: false,
            nativeSpellcheck: true,
            status: false,
            toolbar: toolbar(textarea),
            toolbarTips: true,
            previewRender: function () {
                return '';
            },
            shortcuts: {
                togglePreview: null,
                toggleSideBySide: null,
                toggleFullScreen: null,
                drawImage: null,
                drawTable: null
            },
            uploadImage: false,
            minHeight: '300px'
        });
        textarea.editorialEditor = editor;
        editor.codemirror.on('change', function () {
            changed();
        });
        var panel = tools(textarea);
        if (panel) {
            panel.hidden = false;
        }
    });

    var pending = null;
    document.addEventListener('input', function (event) {
        var picker = event.target.closest ? event.target.closest('[data-link-picker]') : null;
        if (picker && event.target.matches('[data-link-search]')) {
            window.clearTimeout(pending);
            pending = window.setTimeout(function () {
                searchLinks(picker);
            }, SEARCH_DELAY);
        }
    });

    document.addEventListener('change', function (event) {
        var target = event.target;
        if (target.matches && target.matches('[data-link-area]')) {
            searchLinks(target.closest('[data-link-picker]'));
        } else if (target.matches && target.matches('[data-preview-owned]')) {
            generation += 1;
            stale();
            var button = document.getElementById('editorial-preview-button');
            if (button) {
                button.click();
            }
        }
    });

    document.addEventListener('keydown', function (event) {
        if (event.key === 'Enter' && event.target.matches && event.target.matches('[data-link-search]')) {
            event.preventDefault();
            window.clearTimeout(pending);
            searchLinks(event.target.closest('[data-link-picker]'));
        }
    });

    document.addEventListener('click', function (event) {
        var link = event.target.closest ? event.target.closest('[data-codex-link]') : null;
        var field = link ? link.closest('.editorial-markdown') : null;
        var textarea = field ? field.querySelector('textarea[data-markdown-editor]') : null;
        if (textarea && textarea.editorialEditor) {
            textarea.editorialEditor.codemirror.replaceSelection(link.getAttribute('data-codex-link'));
            textarea.editorialEditor.codemirror.focus();
        }
    });

    document.querySelectorAll('form[data-editorial-form]').forEach(function (form) {
        form.addEventListener('input', changed);
        form.addEventListener('change', changed);
        form.addEventListener('submit', function () {
            dirty = false;
        });
    });

    document.querySelectorAll('[data-editorial-discard]').forEach(function (link) {
        link.addEventListener('click', function (event) {
            if (dirty && !window.confirm('Discard your unsaved changes?')) {
                event.preventDefault();
            }
        });
    });

    document.addEventListener('htmx:configRequest', function (event) {
        event.detail.headers['X-Editorial-Generation'] = String(generation);
    });

    document.addEventListener('htmx:beforeSwap', function (event) {
        if (!event.detail.target || event.detail.target.id !== 'editorial-preview') {
            return;
        }
        var sent = event.detail.requestConfig && event.detail.requestConfig.headers
            ? event.detail.requestConfig.headers['X-Editorial-Generation'] : null;
        var status = event.detail.xhr ? event.detail.xhr.status : 0;
        if (sent !== String(generation)) {
            event.detail.shouldSwap = false;
        } else if (status === 403 || status === 409 || status === 422) {
            // Refused previews carry their safe reason in the fragment.
            event.detail.shouldSwap = true;
            event.detail.isError = false;
        }
    });

    document.addEventListener('htmx:afterSwap', function (event) {
        if (event.detail.target && event.detail.target.id === 'editorial-preview') {
            event.detail.target.classList.remove('editorial-preview-stale');
        }
    });

    document.addEventListener('htmx:responseError', function (event) {
        var target = event.detail.target;
        if (target && target.id === 'editorial-preview') {
            target.classList.remove('editorial-preview-stale');
            target.textContent = 'The preview is unavailable. Reload the entry to continue editing.';
        }
    });
}());

/*
 * Server-side relationship search (FR-019). htmx loads result pages from the shared choice rules; nothing is loaded
 * in bulk. Selections survive a new search because checked results move into the field's selection area before the
 * results are replaced, and results already selected there are dropped. Enter in a search box searches instead of
 * saving. Without JavaScript the Search and More buttons re-render the page with the draft instead.
 */
(function () {
    'use strict';

    function dedupe(fieldset) {
        var selected = fieldset.querySelector('[data-relationship-selected]');
        var results = fieldset.querySelector('[data-relationship-results]');
        if (!selected || !results) {
            return;
        }
        selected.querySelectorAll('input[value]').forEach(function (chosen) {
            if (!chosen.value) {
                return;
            }
            results.querySelectorAll('input').forEach(function (offered) {
                var row = offered.closest('.form-check');
                if (offered.value === chosen.value && row) {
                    row.remove();
                }
            });
        });
    }

    document.addEventListener('htmx:beforeSwap', function (event) {
        var target = event.detail.target;
        var status = event.detail.xhr ? event.detail.xhr.status : 0;
        if (target && target.matches && target.matches('[data-relationship-results], [data-link-results]')
            && (status === 403 || status === 409 || status === 422)) {
            // Refused searches carry their safe reason, shown below the search box (FR-021).
            event.detail.shouldSwap = true;
            event.detail.isError = false;
        }
    });

    document.addEventListener('keydown', function (event) {
        var input = event.target;
        if (event.key === 'Enter' && input.matches && input.matches('[data-relationship-search]')) {
            event.preventDefault();
            if (window.htmx) {
                window.htmx.trigger(input, 'relationship-search');
            }
        }
    });

    document.addEventListener('htmx:beforeSwap', function (event) {
        var target = event.detail.target;
        if (!target || !target.matches || !target.matches('[data-relationship-results]')) {
            return;
        }
        var fieldset = target.closest('[data-relationship]');
        var selected = fieldset ? fieldset.querySelector('[data-relationship-selected]') : null;
        if (!selected || !event.detail.shouldSwap) {
            return;
        }
        target.querySelectorAll('input:checked').forEach(function (input) {
            var row = input.closest('.form-check');
            if (row) {
                selected.appendChild(row);
            }
        });
    });

    document.addEventListener('htmx:load', function (event) {
        var fieldset = event.target && event.target.closest ? event.target.closest('[data-relationship]') : null;
        if (fieldset) {
            dedupe(fieldset);
        }
    });

    document.addEventListener('htmx:responseError', function (event) {
        var target = event.detail.target;
        var fieldset = target && target.closest ? target.closest('[data-relationship]') : null;
        var results = fieldset ? fieldset.querySelector('[data-relationship-results]') : null;
        if (results) {
            results.textContent = 'The search is unavailable. Reload the entry to continue editing.';
        }
    });
}());

/*
 * Field-level diagnostics (FR-021). Rejected saves and native previews arrive with the affected controls already
 * marked by the server; refused htmx previews carry the diagnostics tied to controls in a hidden list, which replaces
 * the marks of the form here, and refused searches mark their search box. Each message is placed directly below its
 * control (below the EasyMDE editor for Markdown fields) and referenced through aria-describedby; the summary stays
 * at the top. Only the safe messages of the server are shown, as text.
 */
(function () {
    'use strict';

    function describedBy(control, id, add) {
        var ids = (control.getAttribute('aria-describedby') || '').split(/\s+/).filter(function (value) {
            return value && value !== id;
        });
        if (add) {
            ids.unshift(id);
        }
        if (ids.length) {
            control.setAttribute('aria-describedby', ids.join(' '));
        } else {
            control.removeAttribute('aria-describedby');
        }
    }

    function markdown(control, invalid) {
        var wrapper = control.closest ? control.closest('.editorial-markdown') : null;
        if (wrapper) {
            wrapper.classList.toggle('editorial-field-invalid', invalid);
        }
    }

    function clear(form) {
        form.querySelectorAll('[data-field-problem]').forEach(function (problem) {
            var control = document.getElementById(problem.getAttribute('data-field-problem'));
            if (control) {
                control.classList.remove('is-invalid');
                describedBy(control, problem.id, false);
                markdown(control, false);
            }
            problem.remove();
        });
    }

    function place(control, problem) {
        var help = document.getElementById(control.id + '-help');
        if (help && help.parentNode) {
            help.parentNode.insertBefore(problem, help);
        } else if (control.tagName === 'FIELDSET') {
            control.appendChild(problem);
        } else if (control.type === 'checkbox') {
            control.parentNode.appendChild(problem);
        } else {
            control.parentNode.insertBefore(problem, control.nextSibling);
        }
    }

    function mark(form, items) {
        clear(form);
        items.forEach(function (item) {
            var id = item.getAttribute('data-input');
            var control = id ? document.getElementById(id) : null;
            if (!control || !form.contains(control)) {
                return;
            }
            var problem = document.getElementById(id + '-problem');
            if (!problem) {
                problem = document.createElement('div');
                problem.className = 'invalid-feedback d-block';
                problem.id = id + '-problem';
                problem.setAttribute('data-field-problem', id);
                place(control, problem);
                control.classList.add('is-invalid');
                describedBy(control, problem.id, true);
                markdown(control, true);
            }
            var line = document.createElement('span');
            line.className = 'd-block';
            line.textContent = item.textContent;
            problem.appendChild(line);
        });
    }

    function search(target) {
        var scope = target.closest ? target.closest('[data-relationship], [data-link-picker]') : null;
        var box = scope ? scope.querySelector('[data-relationship-search], [data-link-search]') : null;
        if (!box) {
            return;
        }
        var problem = target.querySelector('[data-search-problem]');
        describedBy(box, box.id + '-problem', false);
        box.classList.toggle('is-invalid', !!problem);
        if (problem) {
            problem.id = box.id + '-problem';
            describedBy(box, problem.id, true);
        }
    }

    document.addEventListener('htmx:afterSwap', function (event) {
        var target = event.detail.target;
        if (!target) {
            return;
        }
        if (target.id === 'editorial-preview') {
            var form = document.getElementById('editorial-form');
            if (form) {
                mark(form, Array.prototype.slice.call(target.querySelectorAll('[data-field-problems] [data-input]')));
            }
        } else {
            search(target);
        }
    });
}());
