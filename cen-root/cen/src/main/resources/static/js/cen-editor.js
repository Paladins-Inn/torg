/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * The editing page of Core Earth News (ADR-065, concept accessability.adoc) on top of the shared Markdown editor and the
 * shared image field of torg-content. Without this script the page works as a plain form.
 *
 * - The teaser and the text become Markdown editors. An image that is dropped on an editor or pasted into it is uploaded
 *   and inserted at the cursor, which then waits at the place of the alternative text. The new image joins the list.
 * - The insert buttons put an image or a link at the cursor of the editor that had the focus last (first the text).
 * - The DCIS search shows its matches while the editor types; a Torg Codex address is checked before the insertion.
 * - The results of the actions of this script are toasts of the shared messages (/torg/js/messages.js, ADR-024). An error
 *   stands at its field and is announced, and so are the start of an upload and the matches of the search.
 * - The summary of the errors, the box of a concurrent change, and the question before a deletion take the focus. The
 *   links of the summary lead into the Markdown editors.
 * - Unsaved text warns before the page is left and keeps the session alive.
 */
(function () {
    'use strict';

    var form = document.querySelector('[data-cen-editor]');
    if (!form) {
        return;
    }
    var SEARCH_DELAY_MS = 300;
    var SESSION_INTERVAL_MS = 600000;
    var messages = window.TorgMessages;
    var inlineError = document.getElementById('cen-inline-error');
    var state = form.querySelector('input[name="state"]');
    var notice = form.querySelector('input[name="notice"]');
    var editors = {};
    var current = null;
    var dirty = form.hasAttribute('data-cen-unsaved');

    function text(key) {
        return form.getAttribute('data-text-' + key);
    }

    function announce(message) {
        messages.announce(message);
    }

    /* A toast; one with a code shows only once at a time. */
    function toast(severity, message, code) {
        if (code && document.querySelector('[data-torg-toast-code="' + code + '"]')) {
            announce(message);
        } else {
            messages.show({ severity: severity, text: message, code: code });
        }
    }

    /* A request of the page; the answer is its text. A failure is an error with the text of the server, if it has one. */
    function request(url, options) {
        return window.fetch(url, Object.assign({ credentials: 'same-origin', redirect: 'error' }, options))
            .then(function (response) {
                return response.text().then(function (body) {
                    if (response.ok) {
                        return body;
                    }
                    var plain = (response.headers.get('Content-Type') || '').indexOf('text/plain') === 0;
                    throw new Error(plain && body ? body : text('failed'));
                });
            }, function () {
                throw new Error(text('failed'));
            });
    }

    /* Images */

    function showInlineError(message) {
        inlineError.textContent = message || '';
        inlineError.hidden = !message;
        if (message) {
            announce(message);
        }
    }

    function addImage(html) {
        var parsed = new window.DOMParser().parseFromString(html, 'text/html');
        var item = document.importNode(parsed.querySelector('[data-cen-image]'), true);
        state.value = item.getAttribute('data-cen-state');
        document.getElementById('cen-image-list').appendChild(item);
        reveal(item);
        // The shared scripts of the image field enhance new content on this event.
        item.dispatchEvent(new CustomEvent('htmx:load', { bubbles: true }));
        return item.getAttribute('data-cen-image');
    }

    function upload(file, editor) {
        var field = document.getElementById('f-new-image-field');
        var limit = parseInt(field.getAttribute('data-max-size'), 10);
        showInlineError(null);
        if (file.size > limit) {
            showInlineError(text('too-large'));
            return;
        }
        var cursor = editor.codemirror.setBookmark(editor.codemirror.getCursor());
        var data = new FormData();
        var csrf = form.querySelector('input[type="hidden"]');
        data.append(csrf.name, csrf.value);
        data.append('language', form.querySelector('input[name="language"]').value);
        data.append('notice', notice.value);
        data.append('newImageFile', file);
        announce(text('uploading'));
        queue = queue.then(function () {
            data.set('state', state.value);
            return request(form.getAttribute('data-cen-inline-url'), { method: 'POST', body: data });
        }).then(function (html) {
            var image = addImage(html);
            editor.codemirror.setCursor(cursor.find());
            window.torgMarkdownEditor.insertImage(editor, 'image:' + image, '');
            toast('success', text('image-inserted-alt'));
        }).catch(function (error) {
            showInlineError(error.message);
        });
    }

    /* Uploads run one after the other, because each one can change the state of the article. */
    var queue = Promise.resolve();

    /* The parts that need this script. */
    function reveal(root) {
        root.querySelectorAll('[data-cen-image-insert], [data-cen-insert-markdown]').forEach(function (part) {
            part.hidden = false;
        });
    }

    /* Links */

    function search() {
        var query = document.getElementById('cen-link-query');
        var results = document.getElementById('cen-link-results');
        var sent = query.value;
        request(form.getAttribute('data-cen-links-url') + '?q=' + encodeURIComponent(sent)).then(function (html) {
            if (query.value === sent) {
                results.innerHTML = html;
                reveal(results);
                announce(results.querySelector('[data-cen-link-count]').textContent);
            }
        }).catch(function (error) {
            results.textContent = error.message;
            announce(error.message);
        });
    }

    function codexError(message) {
        var url = document.getElementById('f-codex-url');
        var box = document.getElementById('f-codex-url-error');
        if (!box) {
            box = document.createElement('div');
            box.id = 'f-codex-url-error';
            box.className = 'cen-field-error';
            url.after(box);
        }
        box.textContent = message || '';
        if (message) {
            url.setAttribute('aria-invalid', 'true');
            url.setAttribute('aria-describedby', box.id);
            url.focus();
        } else {
            url.removeAttribute('aria-invalid');
            url.removeAttribute('aria-describedby');
        }
    }

    function insertCodexLink() {
        var url = document.getElementById('f-codex-url');
        var label = document.getElementById('f-codex-text');
        request(form.getAttribute('data-cen-codex-url') + '?url=' + encodeURIComponent(url.value) + '&text='
            + encodeURIComponent(label.value)).then(function (markdown) {
            codexError(null);
            url.value = '';
            label.value = '';
            insertLink(markdown);
        }).catch(function (error) {
            codexError(error.message);
        });
    }

    function insertLink(markdown) {
        window.torgMarkdownEditor.insert(current, markdown);
        toast('success', text('link-inserted'));
    }

    /* Set-up */

    form.querySelectorAll('textarea[data-torg-markdown-editor]').forEach(function (textarea) {
        var editor = window.torgMarkdownEditor.create(textarea, {
            minHeight: textarea.id === 'f-teaser' ? '6rem' : '24rem',
            onImage: upload
        });
        editors[textarea.id] = editor;
        current = editor;
        editor.codemirror.on('focus', function () {
            current = editor;
        });
        editor.codemirror.on('change', function () {
            dirty = true;
        });
    });
    reveal(form);

    var pending = null;
    form.addEventListener('input', function (event) {
        if (event.target.id === 'cen-link-query') {
            window.clearTimeout(pending);
            pending = window.setTimeout(search, SEARCH_DELAY_MS);
        } else if (event.target.name && event.target.name !== 'codexUrl' && event.target.name !== 'codexText') {
            dirty = true;
        }
    });
    form.addEventListener('keydown', function (event) {
        // The Enter key in the link pickers searches or inserts; it does not save the article.
        var button = { 'cen-link-query': 'cen-link-search', 'f-codex-url': 'cen-codex-insert',
            'f-codex-text': 'cen-codex-insert' }[event.target.id];
        var insertion = event.target.closest('[data-cen-image-insert]');
        if (event.key === 'Enter' && button) {
            event.preventDefault();
            document.getElementById(button).click();
        } else if (event.key === 'Enter' && insertion && event.target.matches('input')) {
            event.preventDefault();
            insertion.querySelector('button').click();
        }
    });
    // The focal point and the frame move without an input event.
    ['pointerup', 'keyup'].forEach(function (type) {
        form.addEventListener(type, function (event) {
            if (event.target.closest('[data-framing-stage], [data-framing-reset], [data-aspect]')
                && event.key !== 'Tab') {
                dirty = true;
            }
        });
    });
    form.addEventListener('click', function (event) {
        var target = event.target.closest('button');
        if (!target) {
            return;
        }
        if (target.id === 'cen-link-search') {
            event.preventDefault();
            window.clearTimeout(pending);
            search();
        } else if (target.id === 'cen-codex-insert') {
            event.preventDefault();
            insertCodexLink();
        } else if (target.hasAttribute('data-cen-insert-markdown')) {
            insertLink(target.getAttribute('data-cen-insert-markdown'));
        } else if (target.hasAttribute('data-cen-insert-image')) {
            var alternative = target.parentNode.querySelector('input').value.trim();
            window.torgMarkdownEditor.insertImage(current, target.getAttribute('data-cen-insert-image'), alternative);
            toast('success', text(alternative ? 'image-inserted' : 'image-inserted-alt'));
        }
    });
    form.addEventListener('submit', function (event) {
        var file = document.getElementById('f-new-image-file');
        var limit = parseInt(document.getElementById('f-new-image-field').getAttribute('data-max-size'), 10);
        if (file.files.length && file.files[0].size > limit) {
            // The server would refuse the whole request of a very large file; the image field already names the reason.
            event.preventDefault();
            file.focus();
            announce(text('too-large'));
        } else if (!event.submitter || !event.submitter.hasAttribute('data-cen-keeps-form')) {
            dirty = false;
        }
    });

    document.addEventListener('click', function (event) {
        var link = event.target.closest('#cen-error-summary a');
        var editor = link ? editors[link.getAttribute('href').slice(1)] : null;
        if (editor) {
            event.preventDefault();
            editor.codemirror.focus();
        }
    });
    window.addEventListener('beforeunload', function (event) {
        if (dirty) {
            event.preventDefault();
        }
    });
    window.setInterval(function () {
        if (dirty) {
            request(form.getAttribute('data-cen-session-url')).catch(function (error) {
                toast('error', error.message, 'cen-session');
            });
        }
    }, SESSION_INTERVAL_MS);

    var focus = document.querySelector('[data-cen-focus]');
    if (focus) {
        focus.focus();
    }
}());
