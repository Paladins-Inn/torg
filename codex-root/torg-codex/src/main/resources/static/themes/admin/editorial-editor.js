/*
 * Torg Codex editorial Markdown editor (ADR-026) and preview tab / window (ADR-034).
 * Enhances the native source textarea with a locally served EasyMDE toolbar for headings, emphasis, lists and
 * ordinary links, plus owner and non-owner DRM conditions for the eligible publication chosen beside the editor and
 * guided Codex links to records found by a server-side search. All of them only insert ordinary source text; the
 * textarea stays the form field, so without this script the native form keeps working.
 * Escape, then Tab or Shift+Tab, leaves the editor; the toolbar has a roving tabindex, and the link picker takes the
 * focus when it opens and gives it back to its button on Escape (A11Y-30, A11Y-31).
 * EasyMDE's client-side preview, autosave, spell-check dictionaries and remote icon fonts are disabled; the only
 * preview is the server-rendered "Simulated reader" fragment. Its ownership switches re-request the preview and are
 * kept by the server-rendered swap; stale preview responses are dropped, and refused previews show their reason.
 * A fresh preview switches to the Preview tab. "Open preview in window" posts the same draft into a named window,
 * which is refreshed with every later preview; its ownership switches are forwarded here (same origin only).
 */
(function () {
    'use strict';

    if (typeof window.EasyMDE !== 'function') {
        return;
    }

    var generation = 0;
    var dirty = false;
    var popup = null;
    var WINDOW_NAME = 'editorial-preview-window';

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
            var button = editor.toolbarElements ? editor.toolbarElements['codex-link'] : null;
            if (button) {
                button.setAttribute('aria-expanded', String(!picker.hidden));
            }
            if (!picker.hidden) {
                picker.querySelector('[data-link-search]').focus();
            }
        }
    }

    /*
     * Keyboard access (A11Y-30, A11Y-31). EasyMDE binds Tab and Shift+Tab to list indentation, so Escape arms a way
     * out: the next Tab or Shift+Tab is ignored by CodeMirror and moves the browser focus. Any other key disarms it;
     * in full-screen mode Escape only leaves the full screen. The toolbar gets a name and a roving tabindex, and the
     * CodeMirror input gets the name and the descriptions of the original field plus the visible key hint.
     */
    function keyboardExit(editor) {
        var cm = editor.codemirror;
        var armed = false;
        cm.on('keydown', function (instance, event) {
            if (event.key === 'Escape') {
                armed = !instance.getOption('fullScreen');
            } else if (event.key === 'Tab' && armed) {
                armed = false;
                event.codemirrorIgnore = true;
            } else if (event.key !== 'Shift') {
                armed = false;
            }
        });
        cm.on('blur', function () {
            armed = false;
        });
    }

    function enabledButtons(bar) {
        return Array.prototype.filter.call(bar.querySelectorAll('button'), function (button) {
            return !button.disabled && !button.hidden;
        });
    }

    function rove(bar, target) {
        enabledButtons(bar).forEach(function (button) {
            button.tabIndex = button === target ? 0 : -1;
        });
    }

    var ROVING_KEYS = { ArrowRight: 1, ArrowLeft: -1 };

    function rovingToolbar(bar, name) {
        var buttons = enabledButtons(bar);
        if (!buttons.length) {
            return;
        }
        bar.setAttribute('aria-label', 'Formatting tools: ' + name);
        rove(bar, buttons[0]);
        bar.addEventListener('focusin', function (event) {
            if (event.target.matches('button')) {
                rove(bar, event.target);
            }
        });
        bar.addEventListener('keydown', function (event) {
            var all = enabledButtons(bar);
            var index = all.indexOf(event.target);
            var next;
            if (index < 0) {
                return;
            }
            if (event.key === 'Home') {
                next = all[0];
            } else if (event.key === 'End') {
                next = all[all.length - 1];
            } else if (ROVING_KEYS[event.key]) {
                next = all[(index + ROVING_KEYS[event.key] + all.length) % all.length];
            } else {
                return;
            }
            event.preventDefault();
            rove(bar, next);
            next.focus();
        });
    }

    function describedIds(textarea, keys) {
        return (textarea.getAttribute('aria-describedby') || '').split(/\s+/).filter(function (id) {
            return id && id !== keys;
        }).concat(keys ? [keys] : []).join(' ');
    }

    function accessibleInput(editor, textarea) {
        var input = editor.codemirror.getInputField();
        var label = document.getElementById(textarea.id + '-label');
        var keys = document.getElementById(textarea.id + '-keys');
        if (keys) {
            keys.hidden = false;
        }
        if (label) {
            input.setAttribute('aria-labelledby', label.id);
        }
        function describe() {
            var ids = describedIds(textarea, keys ? keys.id : null);
            if (ids) {
                input.setAttribute('aria-describedby', ids);
            }
        }
        describe();
        // Field problems change the descriptions of the original field later (FR-021).
        new window.MutationObserver(describe).observe(textarea, { attributes: true,
            attributeFilter: ['aria-describedby'] });
        if (editor.toolbar_div) {
            rovingToolbar(editor.toolbar_div, label ? label.textContent.trim() : textarea.name);
        }
        var codexLink = editor.toolbarElements ? editor.toolbarElements['codex-link'] : null;
        var picker = document.getElementById(textarea.id + '-link-picker');
        if (codexLink && picker) {
            codexLink.setAttribute('aria-controls', picker.id);
            codexLink.setAttribute('aria-expanded', 'false');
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
            // The results element is the source, so its hx-status rules let refusals swap.
            window.htmx.ajax('GET', '/admin/catalog/' + encodeURIComponent(area) + '/links?q='
                + encodeURIComponent(query), { source: results, target: results, swap: 'innerHTML' });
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
        keyboardExit(editor);
        accessibleInput(editor, textarea);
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
        } else if (event.key === 'Escape' && event.target.closest && event.target.closest('[data-link-picker]')) {
            // Escape closes the link picker and returns the focus to its toolbar button (A11Y-30).
            var field = event.target.closest('.editorial-markdown');
            var textarea = field.querySelector('textarea[data-markdown-editor]');
            event.preventDefault();
            linkPicker(textarea.editorialEditor);
            var button = textarea.editorialEditor.toolbarElements['codex-link'];
            rove(button.parentNode, button);
            button.focus();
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
        form.addEventListener('submit', function (event) {
            if (!event.submitter || !event.submitter.hasAttribute('data-preview-window')) {
                dirty = false;
            }
        });
    });

    document.querySelectorAll('[data-editorial-discard]').forEach(function (link) {
        link.addEventListener('click', function (event) {
            if (dirty && !window.confirm('Discard your unsaved changes?')) {
                event.preventDefault();
            }
        });
    });

    function htmxTarget(event) {
        return event.detail && event.detail.ctx ? event.detail.ctx.target : null;
    }

    function refused(event) {
        var response = event.detail && event.detail.ctx ? event.detail.ctx.response : null;
        var status = response ? response.status : 0;
        return status === 403 || status === 409 || status === 422;
    }

    // htmx fires htmx:after:swap also when nothing was swapped (swap "none", for example after an error response).
    // Refusals (403, 409, 422) are swapped on purpose by the hx-status rules.
    function swapped(event) {
        var ctx = event.detail && event.detail.ctx;
        var status = ctx && ctx.response ? ctx.response.status : 0;
        return !!ctx && String(ctx.swap || '').trim().split(/\s+/)[0] !== 'none' && (status < 400 || refused(event));
    }

    document.addEventListener('htmx:config:request', function (event) {
        event.detail.ctx.request.headers['X-Editorial-Generation'] = String(generation);
    });

    // Refused previews (403, 409, 422) carry their safe reason in the fragment; the hx-status rules of the preview
    // button swap them. A preview of an older generation is dropped.
    document.addEventListener('htmx:before:swap', function (event) {
        var target = htmxTarget(event);
        if (!target || target.id !== 'editorial-preview') {
            return;
        }
        var sent = event.detail.ctx.request.headers['X-Editorial-Generation'];
        if (sent !== String(generation)) {
            event.preventDefault();
        }
    });

    function previewTab() {
        var tab = document.getElementById('editorial-tab-preview');
        if (tab && window.bootstrap && window.bootstrap.Tab) {
            window.bootstrap.Tab.getOrCreateInstance(tab).show();
        }
    }

    function refreshWindow() {
        var form = document.getElementById('editorial-form');
        var button = document.getElementById('editorial-preview-window');
        if (popup && !popup.closed && form && button && form.requestSubmit) {
            form.requestSubmit(button);
        }
    }

    document.addEventListener('htmx:after:swap', function (event) {
        var target = htmxTarget(event);
        if (target && target.id === 'editorial-preview' && swapped(event)) {
            target.classList.remove('editorial-preview-stale');
            previewTab();
            refreshWindow();
        }
    });

    document.addEventListener('click', function (event) {
        var button = event.target.closest ? event.target.closest('[data-preview-window]') : null;
        if (button) {
            // Open (or reuse) the named window first so later previews can refresh it; the form POST fills it.
            popup = window.open('', WINDOW_NAME);
        }
    });

    var previewTabButton = document.getElementById('editorial-tab-preview');
    if (previewTabButton) {
        previewTabButton.addEventListener('shown.bs.tab', function () {
            var preview = document.getElementById('editorial-preview');
            var button = document.getElementById('editorial-preview-button');
            if (preview && button && (preview.classList.contains('editorial-preview-stale')
                || !preview.querySelector('.editorial-preview-card'))) {
                button.click();
            }
        });
    }

    window.addEventListener('message', function (event) {
        var data = event.data;
        if (event.origin !== window.location.origin || !data || data.type !== 'editorial-preview-owned'
            || typeof data.value !== 'string') {
            return;
        }
        var form = document.getElementById('editorial-form');
        var toggle = document.getElementById('preview-owned-' + data.value);
        if (!toggle && form) {
            // The editor shows no preview yet: carry the switch as a hidden field of the form.
            toggle = document.createElement('input');
            toggle.type = 'checkbox';
            toggle.hidden = true;
            toggle.name = 'preview.owned';
            toggle.value = data.value;
            toggle.id = 'preview-owned-' + data.value;
            toggle.setAttribute('form', 'editorial-form');
            toggle.setAttribute('data-preview-owned', '');
            form.appendChild(toggle);
        }
        if (toggle) {
            toggle.checked = !!data.checked;
            toggle.dispatchEvent(new Event('change', { bubbles: true }));
        }
    });

    document.addEventListener('htmx:response:error', function (event) {
        var target = htmxTarget(event);
        if (target && target.id === 'editorial-preview' && !refused(event)) {
            target.classList.remove('editorial-preview-stale');
            target.textContent = 'The preview is unavailable. Reload the entry to continue editing.';
        }
    });
}());

/*
 * Searchable selects (ADR-034). Tom Select enhances every select marked data-tom-select: small permitted sets are
 * already rendered as options, larger ones load server-rendered <option> pages from data-options-url while typing.
 * Multiple selects show removable chips. Tag selects (data-creatable) accept new names, posted as "new:<name>" (ADR-035). Without this
 * script, or without Tom Select, the native selects and the search fallback keep working.
 */
(function () {
    'use strict';

    var NEW_PREFIX = 'new:';
    var MAX_NEW_LENGTH = 64;

    function load(url, query, callback) {
        var target = url + (url.indexOf('?') >= 0 ? '&' : '?') + 'q=' + encodeURIComponent(query || '');
        window.fetch(target, { credentials: 'same-origin', headers: { 'Accept': 'text/html' } })
            .then(function (response) {
                return response.ok ? response.text() : Promise.reject(response.status);
            })
            .then(function (html) {
                var parsed = new window.DOMParser().parseFromString(html, 'text/html');
                callback(Array.prototype.map.call(parsed.querySelectorAll('[data-options] option'), function (option) {
                    return { value: option.value, text: option.textContent };
                }));
            })
            .catch(function () {
                callback();
            });
    }

    function enhance(select) {
        if (select.tomselect || typeof window.TomSelect !== 'function') {
            return;
        }
        var url = select.getAttribute('data-options-url');
        var creatable = select.getAttribute('data-creatable') === 'true';
        var settings = {
            plugins: select.multiple ? ['remove_button'] : [],
            allowEmptyOption: !select.multiple,
            maxOptions: null,
            persist: false,
            create: creatable ? function (input) {
                var name = input.trim();
                return { value: NEW_PREFIX + name, text: name };
            } : false,
            createFilter: function (input) {
                var name = input.trim();
                return name.length > 0 && name.length <= MAX_NEW_LENGTH;
            },
            render: {
                item: function (data, escape) {
                    var created = String(data.value).indexOf(NEW_PREFIX) === 0
                        ? ' <span class="badge text-bg-info">new</span>' : '';
                    return '<div>' + escape(data.text) + created + '</div>';
                },
                option_create: function (data, escape) {
                    return '<div class="create">Create tag <strong>' + escape(data.input) + '</strong></div>';
                },
                no_results: function () {
                    return '<div class="no-results">No matching record</div>';
                }
            }
        };
        if (url) {
            settings.preload = 'focus';
            settings.load = function (query, callback) {
                load(url, query, callback);
            };
        }
        new window.TomSelect(select, settings);
    }

    document.querySelectorAll('[data-relationship-fallback]').forEach(function (fallback) {
        if (typeof window.TomSelect === 'function') {
            fallback.hidden = true;
        }
    });
    document.querySelectorAll('select[data-tom-select]').forEach(enhance);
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
        [control, control.tomselect ? control.tomselect.control_input : null].forEach(function (element) {
            if (!element) {
                return;
            }
            if (ids.length) {
                element.setAttribute('aria-describedby', ids.join(' '));
            } else {
                element.removeAttribute('aria-describedby');
            }
        });
    }

    function markdown(control, invalid) {
        var wrapper = control.closest ? control.closest('.editorial-markdown') : null;
        if (wrapper) {
            wrapper.classList.toggle('editorial-field-invalid', invalid);
        }
        if (control.tomselect) {
            control.tomselect.wrapper.classList.toggle('is-invalid', invalid);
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
        } else if (control.tomselect) {
            var wrapper = control.tomselect.wrapper;
            wrapper.parentNode.insertBefore(problem, wrapper.nextSibling);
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
        var scope = target.closest ? target.closest('[data-link-picker]') : null;
        var box = scope ? scope.querySelector('[data-link-search]') : null;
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

    // htmx fires htmx:after:swap also when nothing was swapped (swap "none", for example after an error response);
    // refusals (403, 409, 422) are swapped on purpose and carry the diagnostics.
    function swappedOrRefused(event) {
        var ctx = event.detail && event.detail.ctx;
        var status = ctx && ctx.response ? ctx.response.status : 0;
        var refusal = status === 403 || status === 409 || status === 422;
        return !!ctx && String(ctx.swap || '').trim().split(/\s+/)[0] !== 'none' && (status < 400 || refusal);
    }

    document.addEventListener('htmx:after:swap', function (event) {
        var target = event.detail && event.detail.ctx ? event.detail.ctx.target : null;
        if (!target || !swappedOrRefused(event)) {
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
