/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * The shared Markdown editor of the forms (ADR-026, concept accessability.adoc): EasyMDE on a native text area, which
 * stays the form field, so without this script the form keeps working. The page loads EasyMDE (WebJar easymde) before
 * this script and calls window.torgMarkdownEditor.create(textarea, options) for each text area.
 *
 * - The toolbar has headings, emphasis, lists, and links; options.tools adds buttons of the application. The preview,
 *   the automatic storage, the dictionaries, and the remote icon fonts of EasyMDE are off.
 * - EasyMDE binds Tab and Shift+Tab to list indentation, so Escape arms a way out: the next Tab or Shift+Tab moves the
 *   focus. Any other key disarms it; in full-screen mode Escape only leaves the full screen. The element <id>-keys with
 *   the hint becomes visible.
 * - The toolbar has a name and a roving tabindex (arrow keys, Home, End).
 * - The input of CodeMirror takes the name (<id>-label), the descriptions, the language, and the invalid state of the
 *   text area, also when they change later.
 * - With options.onImage(file, editor), an image file that is dropped on the editor or pasted into it goes to the
 *   application, after the cursor moved to the place of the drop. A pasted text stays a text.
 *
 * The texts come from the data attributes data-text-<key> of the text area (bundle i18n/torg-markdown-editor, fragment
 * torg/markdown/markdownEditor.jte); English is the default.
 */
(function () {
    'use strict';

    var TEXTS = {
        toolbar: 'Formatting tools: {0}',
        heading: 'Heading',
        bold: 'Bold',
        italic: 'Italic',
        'unordered-list': 'Bulleted list',
        'ordered-list': 'Numbered list',
        link: 'Link'
    };
    var ROVING_KEYS = { ArrowRight: 1, ArrowLeft: -1 };
    var MIN_HEIGHT = '300px';

    function text(textarea, key) {
        return textarea.getAttribute('data-text-' + key) || TEXTS[key];
    }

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

    function rovingToolbar(bar, name) {
        var buttons = enabledButtons(bar);
        if (!buttons.length) {
            return;
        }
        bar.setAttribute('aria-label', name);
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

    /* The text of a label without parts that are hidden from screen readers, for example a visible marker. */
    function labelText(label) {
        var copy = label.cloneNode(true);
        copy.querySelectorAll('[aria-hidden="true"]').forEach(function (part) {
            part.remove();
        });
        return copy.textContent.trim();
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
        if (input.tagName !== 'TEXTAREA') {
            // On touch devices CodeMirror types into an editable element, which has no role of its own.
            input.setAttribute('role', 'textbox');
            input.setAttribute('aria-multiline', 'true');
        }
        if (textarea.lang) {
            editor.codemirror.getWrapperElement().lang = textarea.lang;
        }
        if (textarea.required) {
            input.setAttribute('aria-required', 'true');
        }
        function states() {
            var ids = describedIds(textarea, keys ? keys.id : null);
            if (ids) {
                input.setAttribute('aria-describedby', ids);
            }
            if (textarea.getAttribute('aria-invalid') === 'true') {
                input.setAttribute('aria-invalid', 'true');
            } else {
                input.removeAttribute('aria-invalid');
            }
        }
        states();
        // Field problems change the descriptions and the invalid state of the original field later.
        new window.MutationObserver(states).observe(textarea, { attributes: true,
            attributeFilter: ['aria-describedby', 'aria-invalid'] });
        if (editor.toolbar_div) {
            rovingToolbar(editor.toolbar_div, text(textarea, 'toolbar').replace('{0}', function () {
                return label ? labelText(label) : textarea.name;
            }));
        }
    }

    function standardTools(textarea) {
        var E = window.EasyMDE;
        function tool(name, action, icon) {
            return { name: name, action: action, className: 'bi ' + icon, title: text(textarea, name) };
        }
        return [
            tool('heading', E.toggleHeading2, 'bi-type-h2'),
            tool('bold', E.toggleBold, 'bi-type-bold'),
            tool('italic', E.toggleItalic, 'bi-type-italic'),
            '|',
            tool('unordered-list', E.toggleUnorderedList, 'bi-list-ul'),
            tool('ordered-list', E.toggleOrderedList, 'bi-list-ol'),
            '|',
            tool('link', E.drawLink, 'bi-link-45deg')
        ];
    }

    function imageFile(transfer) {
        return Array.prototype.find.call(transfer && transfer.files ? transfer.files : [], function (file) {
            return /^image\//.test(file.type || '');
        });
    }

    function imageDrop(editor, onImage) {
        var cm = editor.codemirror;
        cm.on('drop', function (instance, event) {
            var file = imageFile(event.dataTransfer);
            if (file) {
                event.preventDefault();
                instance.setCursor(instance.coordsChar({ left: event.clientX, top: event.clientY }, 'window'));
                onImage(file, editor);
            }
        });
        cm.on('paste', function (instance, event) {
            var file = imageFile(event.clipboardData);
            if (file && !event.clipboardData.getData('text/plain')) {
                event.preventDefault();
                onImage(file, editor);
            }
        });
    }

    /*
     * Turns a text area into the editor. The options:
     *   tools     further buttons of the toolbar, in the format of EasyMDE;
     *   onImage   takes an image file that was dropped or pasted;
     *   minHeight the smallest height, by default 300px.
     * Returns the EasyMDE instance, or null without EasyMDE.
     */
    function create(textarea, options) {
        if (typeof window.EasyMDE !== 'function') {
            return null;
        }
        var settings = options || {};
        var editor = new window.EasyMDE({
            element: textarea,
            forceSync: true,
            autoDownloadFontAwesome: false,
            spellChecker: false,
            nativeSpellcheck: true,
            status: false,
            toolbar: standardTools(textarea).concat(settings.tools || []),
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
            minHeight: settings.minHeight || MIN_HEIGHT
        });
        keyboardExit(editor);
        accessibleInput(editor, textarea);
        if (settings.onImage) {
            imageDrop(editor, settings.onImage);
        }
        return editor;
    }

    /* Moves the focus and the one tab stop of the toolbar to a button, for example after its panel closed. */
    function focusTool(editor, name) {
        var button = editor.toolbarElements[name];
        rove(button.parentNode, button);
        button.focus();
    }

    /* Inserts Markdown at the cursor, in place of the selection, and moves the focus into the editor. */
    function insert(editor, markdown) {
        editor.codemirror.replaceSelection(markdown);
        editor.codemirror.focus();
    }

    /* Inserts an image. Without an alternative text the cursor waits at its place. */
    function insertImage(editor, address, alternativeText) {
        var alternative = String(alternativeText || '').trim().replace(/\s+/g, ' ').replace(/([\\[\]])/g, '\\$1');
        insert(editor, '![' + alternative + '](' + address + ')');
        if (!alternative) {
            var cursor = editor.codemirror.getCursor();
            editor.codemirror.setCursor({ line: cursor.line, ch: cursor.ch - ('](' + address + ')').length });
        }
    }

    window.torgMarkdownEditor = { create: create, focusTool: focusTool, insert: insert, insertImage: insertImage };
}());
