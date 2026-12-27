/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * Progressive enhancement of the shared image field torg/images/imageField.jte (ADR-042, concept accessability.adoc).
 * Without this script the native file and URL inputs work alone.
 *
 * - The drop text of every field ([data-torg-image-field]) becomes visible and describes the file input.
 * - A file dropped on a field goes into its file input (DataTransfer). An image dragged from another browser tab puts
 *   its address into the URL input, if the field offers it (data-url-drop).
 * - Pasting an image file (Ctrl+V or Cmd+V) while the focus is in a field puts it into the file input. A page with a
 *   single field also takes the paste while the focus is outside any input.
 * - A chosen file shows a preview and gets hints on type and size (data-accept, data-max-size). The hints are text at
 *   the file input, linked with aria-describedby and marked with aria-invalid; the server checks the image again.
 * - Status messages are dispatched as the bubbling DOM event "torg:announce" with detail.message. The application
 *   passes them to its live region (the DCIS: dcis.announce) and calls preventDefault() when it did.
 */
(function () {
    'use strict';

    var FIELD = '[data-torg-image-field]';
    var ANNOUNCE_EVENT = 'torg:announce';
    var DRAG_CLASSES = ['border-primary', 'bg-body-tertiary'];
    var MIB = 1048576;
    var KIB = 1024;
    var previews = new WeakMap();

    function format(template, args) {
        return String(template || '').replace(/\{(\d+)}/g, function (match, index) {
            var value = args[Number(index)];
            return value == null ? match : String(value);
        });
    }

    function announce(field, message) {
        if (!message) {
            return;
        }
        field.dispatchEvent(new CustomEvent(ANNOUNCE_EVENT, {
            bubbles: true, cancelable: true, detail: {message: message}
        }));
    }

    function fileInput(field) {
        return field.querySelector('input[type="file"]');
    }

    function urlInput(field) {
        return field.querySelector('input[id$="-url"]');
    }

    function sizeText(bytes) {
        var locale = document.documentElement.lang || undefined;
        if (bytes >= MIB) {
            return (bytes / MIB).toLocaleString(locale, {maximumFractionDigits: 1}) + ' MiB';
        }
        return Math.ceil(bytes / KIB).toLocaleString(locale) + ' KiB';
    }

    function accepted(field, file) {
        var accept = (field.getAttribute('data-accept') || '').split(',').map(function (type) {
            return type.trim().toLowerCase();
        }).filter(Boolean);
        return accept.length === 0 || accept.indexOf((file.type || '').toLowerCase()) >= 0;
    }

    function describe(input, id, add) {
        var ids = (input.getAttribute('aria-describedby') || '').split(/\s+/).filter(function (part) {
            return part && part !== id;
        });
        if (add) {
            ids.push(id);
        }
        if (ids.length) {
            input.setAttribute('aria-describedby', ids.join(' '));
        } else {
            input.removeAttribute('aria-describedby');
        }
    }

    function setClientError(field, message) {
        var input = fileInput(field);
        var box = document.getElementById(input.id.replace(/-file$/, '') + '-client-error');
        var serverError = document.getElementById(input.id.replace(/-file$/, '') + '-error');
        box.textContent = message || '';
        box.hidden = !message;
        describe(input, box.id, !!message);
        if (message || serverError) {
            input.classList.add('is-invalid');
            input.setAttribute('aria-invalid', 'true');
        } else {
            input.classList.remove('is-invalid');
            input.removeAttribute('aria-invalid');
        }
    }

    function check(field, file) {
        var maxSize = parseInt(field.getAttribute('data-max-size') || '0', 10);
        if (!accepted(field, file)) {
            return format(field.getAttribute('data-text-type'), [file.name]);
        }
        if (maxSize > 0 && file.size > maxSize) {
            return format(field.getAttribute('data-text-size'), [file.name, sizeText(maxSize)]);
        }
        return null;
    }

    function showPreview(field, file) {
        var box = field.querySelector('[id$="-preview"]');
        if (!box) {
            return;
        }
        var state = previews.get(box);
        if (!state) {
            state = {original: Array.prototype.slice.call(box.childNodes), url: null};
            previews.set(box, state);
        }
        if (state.url) {
            URL.revokeObjectURL(state.url);
            state.url = null;
        }
        if (!file || !/^image\//.test(file.type || '')) {
            box.replaceChildren.apply(box, state.original);
            return;
        }
        state.url = URL.createObjectURL(file);
        var img = document.createElement('img');
        img.src = state.url;
        img.alt = field.getAttribute('data-text-preview') || '';
        box.replaceChildren(img);
    }

    function onChange(field) {
        var input = fileInput(field);
        var file = input.files && input.files.length ? input.files[0] : null;
        showPreview(field, file);
        if (!file) {
            setClientError(field, null);
            return;
        }
        var problem = check(field, file);
        setClientError(field, problem);
        announce(field, problem || format(field.getAttribute('data-text-chosen'), [file.name]));
    }

    function firstImageFile(files) {
        for (var i = 0; files && i < files.length; i++) {
            if (/^image\//.test(files[i].type || '')) {
                return files[i];
            }
        }
        return files && files.length ? files[0] : null;
    }

    function takeFile(field, file) {
        var input = fileInput(field);
        var transfer = new DataTransfer();
        transfer.items.add(file);
        input.files = transfer.files;
        input.dispatchEvent(new Event('change', {bubbles: true}));
    }

    function droppedUrl(transfer) {
        var list = transfer.getData('text/uri-list') || '';
        var lines = list.split(/\r?\n/).filter(function (line) {
            return line && line.charAt(0) !== '#';
        });
        var candidate = (lines[0] || '').trim();
        return /^https?:\/\//i.test(candidate) ? candidate : null;
    }

    function onDrop(field, event) {
        event.preventDefault();
        highlight(field, false);
        var transfer = event.dataTransfer;
        var file = transfer ? firstImageFile(transfer.files) : null;
        if (file) {
            takeFile(field, file);
            return;
        }
        var url = transfer && field.hasAttribute('data-url-drop') ? droppedUrl(transfer) : null;
        var target = urlInput(field);
        if (url && target) {
            target.value = url;
            target.dispatchEvent(new Event('input', {bubbles: true}));
            target.dispatchEvent(new Event('change', {bubbles: true}));
            announce(field, field.getAttribute('data-text-url-inserted'));
            return;
        }
        announce(field, field.getAttribute('data-text-no-image'));
    }

    function highlight(field, on) {
        var text = field.querySelector('.torg-image-drop-text');
        if (text) {
            DRAG_CLASSES.forEach(function (name) {
                text.classList.toggle(name, on);
            });
        }
    }

    function fieldOf(event) {
        var field = event.target && event.target.closest ? event.target.closest(FIELD) : null;
        // A field that only frames a stored image has no file input and takes no file.
        return field && fileInput(field) ? field : null;
    }

    function editable(element) {
        return element && (element.isContentEditable
            || (element.tagName === 'INPUT' && element.type !== 'file' && element.type !== 'checkbox')
            || element.tagName === 'TEXTAREA');
    }

    function pasteField(event) {
        var field = fieldOf(event);
        if (field) {
            return field;
        }
        var all = Array.prototype.filter.call(document.querySelectorAll(FIELD), fileInput);
        return all.length === 1 && !editable(document.activeElement) ? all[0] : null;
    }

    function onPaste(event) {
        var field = pasteField(event);
        var files = event.clipboardData ? event.clipboardData.files : null;
        var file = firstImageFile(files);
        if (!field || !file || (editable(event.target) && event.clipboardData.getData('text/plain'))) {
            // A text pasted into a text input stays a text.
            return;
        }
        event.preventDefault();
        takeFile(field, file);
    }

    function enhance(root) {
        var fields = [];
        if (root.matches && root.matches(FIELD)) {
            fields.push(root);
        }
        if (root.querySelectorAll) {
            fields = fields.concat(Array.prototype.slice.call(root.querySelectorAll(FIELD)));
        }
        fields.forEach(function (field) {
            var text = field.querySelector('.torg-image-drop-text');
            var input = fileInput(field);
            if (!text || !input || field.hasAttribute('data-torg-image-ready')) {
                return;
            }
            field.setAttribute('data-torg-image-ready', '');
            text.hidden = false;
            describe(input, text.id, true);
        });
    }

    document.addEventListener('change', function (event) {
        var field = fieldOf(event);
        if (field && event.target === fileInput(field)) {
            onChange(field);
        }
    });
    document.addEventListener('dragover', function (event) {
        var field = fieldOf(event);
        if (field) {
            event.preventDefault();
            highlight(field, true);
        }
    });
    document.addEventListener('dragleave', function (event) {
        var field = fieldOf(event);
        if (field && !field.contains(event.relatedTarget)) {
            highlight(field, false);
        }
    });
    document.addEventListener('drop', function (event) {
        var field = fieldOf(event);
        if (field) {
            onDrop(field, event);
        }
    });
    document.addEventListener('paste', onPaste);
    document.addEventListener('htmx:load', function (event) {
        enhance(event.target);
    });

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', function () {
            enhance(document);
        });
    } else {
        enhance(document);
    }

    window.torgImageField = {enhance: enhance, format: format};
})();
