/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * Accessible searchable select boxes of the Torg Platform (ADR-034, concept accessability.adoc A11Y-11 and A11Y-32),
 * shared by the applications. It needs Tom Select (tom-select.complete.min.js) on the page; without JavaScript or
 * without Tom Select, the native select boxes keep working. htmx may run the script again when it restores the history,
 * so it registers itself only once.
 *
 * Each control gets what the accessibility concept asks for: the label and the chosen entries as the name of the search
 * field, the description, the controlled elements, and the required state of the select, the invalid state and the
 * visible message of a refused form submission (with the focus on the control if it is the first refused field), a
 * hint, a polite status with the number of matching entries, and names for the remove buttons.
 *
 * Configuration through the data attributes of this script tag:
 * - data-hint, data-results, data-no-results, data-remove: the texts, from the application, for example from the
 *   bundle i18n/torg-searchable-selects; {0} stands for the number of matches or the name of an entry. Without them,
 *   the English texts of that bundle apply.
 * - data-auto="false": no automatic enhancement. The application calls TorgSearchableSelects.enhance(select, settings)
 *   itself, for example with remote options. Otherwise every select box with more than data-threshold entries (default
 *   20; options with a value) is enhanced at load and in content that htmx swaps in, except select boxes with
 *   data-searchable="false". When htmx swaps the options of an enhanced select, the control reads them again; a
 *   control whose select left the page is destroyed.
 *
 * TorgSearchableSelects.announce: an optional function(text) of the application. When it is set, the number of
 * matching entries goes through it, for example into the one live region of the layout, instead of the polite status
 * of the control.
 */
(function () {
    'use strict';

    if (window.TorgSearchableSelects) {
        return;
    }

    var DEFAULT_TEXTS = {
        hint: 'Type to filter the list.',
        results: 'Matching entries: {0}',
        noResults: 'No matching entry',
        remove: 'Remove {0}'
    };
    var DEFAULT_THRESHOLD = 20;
    var instances = new Set();
    var script = document.currentScript;
    var config = script ? script.dataset : {};
    var threshold = parseInt(config.threshold || String(DEFAULT_THRESHOLD), 10);
    var api = { instances: instances, announce: null };
    window.TorgSearchableSelects = api;

    function text(name, value) {
        return (config[name] || DEFAULT_TEXTS[name]).replace('{0}', value === undefined ? '' : String(value));
    }

    function escape(value) {
        var element = document.createElement('div');
        element.textContent = value;
        return element.innerHTML;
    }

    function hidden(id) {
        var element = document.createElement('span');
        element.id = id;
        element.className = 'visually-hidden';
        return element;
    }

    function ids(element, name) {
        return (element.getAttribute(name) || '').split(/\s+/).filter(Boolean);
    }

    function setIds(element, name, list) {
        var unique = list.filter(function (id, index) {
            return id && list.indexOf(id) === index;
        });
        if (unique.length) {
            element.setAttribute(name, unique.join(' '));
        } else {
            element.removeAttribute(name);
        }
    }

    function entries(select) {
        return Array.prototype.filter.call(select.options, function (option) {
            return option.value !== '';
        }).length;
    }

    function itemText(item) {
        // The remove button of a select with several choices is the last child; the entry is the text before it. A
        // badge inside the entry (for example "new") is no part of its name.
        var copy = item.cloneNode(true);
        copy.querySelectorAll('.remove, .badge').forEach(function (part) {
            part.remove();
        });
        return copy.textContent.trim();
    }

    /*
     * The name of the search field is its label followed by a hidden text with the chosen entries, so a screen reader
     * reads the value. The text holds the entries only, never the names of the remove buttons.
     */
    function name(control, label, value) {
        var chosen = Array.prototype.map.call(control.control.querySelectorAll('.item'), function (item) {
            var entry = itemText(item);
            var remove = item.querySelector('.remove');
            if (remove) {
                remove.setAttribute('aria-label', text('remove', entry));
                remove.title = text('remove', entry);
            }
            return entry;
        });
        value.textContent = chosen.join(', ');
        setIds(control.control_input, 'aria-labelledby', label.concat([value.id]));
    }

    /* The first field of the form that the browser refuses takes the focus, in the order of the form. */
    function firstRefused(select) {
        if (!select.form) {
            return true;
        }
        var refused = Array.prototype.filter.call(select.form.elements, function (element) {
            return element.willValidate && !element.validity.valid;
        });
        return refused[0] === select;
    }

    function describe(select, control) {
        var input = control.control_input;
        var label = ids(input, 'aria-labelledby');
        if (!label.length && input.getAttribute('aria-label')) {
            input.id = input.id || control.inputId + '-ts-control';
            label = [input.id];
        }
        var hint = hidden(control.inputId + '-ts-hint');
        hint.textContent = text('hint');
        var status = hidden(control.inputId + '-ts-status');
        status.setAttribute('role', 'status');
        status.setAttribute('aria-live', 'polite');
        status.setAttribute('aria-atomic', 'true');
        var value = hidden(control.inputId + '-ts-value');
        control.wrapper.appendChild(hint);
        control.wrapper.appendChild(status);
        control.wrapper.appendChild(value);
        // The hint stays in the description when the application changes it later, for example for a field error.
        input.setAttribute('data-ts-hint', hint.id);
        // The message of a refused submission, visible below the control and its description while it applies.
        // A message element left behind by a control whose select was swapped out alone is removed first, so the id
        // stays unique.
        var stale = document.getElementById(control.inputId + '-ts-error');
        if (stale) {
            stale.remove();
        }
        var error = document.createElement('div');
        error.id = control.inputId + '-ts-error';
        // No d-block: it would beat the hidden attribute (both !important); the is-invalid wrapper shows the message.
        error.className = 'invalid-feedback';
        error.hidden = true;
        control.wrapper.insertAdjacentElement('afterend', error);

        function mark(state, message) {
            if (state) {
                input.setAttribute('aria-invalid', 'true');
            } else {
                input.removeAttribute('aria-invalid');
                status.textContent = '';
            }
            control.wrapper.classList.toggle('is-invalid', state);
            error.textContent = state && message ? message : '';
            error.hidden = !error.textContent;
            var described = ids(input, 'aria-describedby').filter(function (id) {
                return id !== error.id;
            });
            setIds(input, 'aria-describedby', error.hidden ? described : [error.id].concat(described));
        }

        function count() {
            var message = control.inputValue() ? text('results', control.currentResults.items.length) : '';
            if (typeof api.announce === 'function') {
                if (message) {
                    api.announce(message);
                }
            } else {
                status.textContent = message;
            }
        }

        setIds(input, 'aria-describedby', [hint.id].concat(ids(select, 'aria-describedby')));
        setIds(input, 'aria-controls', ids(input, 'aria-controls').concat(ids(select, 'aria-controls')));
        if (select.required) {
            input.setAttribute('aria-required', 'true');
        }
        // A select that the server marked as invalid keeps the mark on its control; the server shows the message.
        mark(select.getAttribute('aria-invalid') === 'true' || select.classList.contains('is-invalid'));
        name(control, label, value);

        control.on('type', count);
        control.on('load', count);
        control.on('item_add', function () {
            status.textContent = '';
            name(control, label, value);
        });
        control.on('item_remove', function () {
            name(control, label, value);
        });
        control.on('sync', function () {
            name(control, label, value);
        });

        // A refused submission: the browser cannot show its message at the hidden select, so the control shows it and
        // takes the focus if it is the first refused field of the form.
        select.addEventListener('invalid', function (event) {
            event.preventDefault();
            mark(true, select.validationMessage);
            if (firstRefused(select)) {
                control.focus();
            }
        });
        // A choice clears the mark and the message; a change made to the select itself (not by the control) is shown
        // by the control.
        select.addEventListener('change', function () {
            mark(false);
            var chosen = Array.prototype.filter.call(select.options, function (option) {
                return option.selected;
            }).map(function (option) {
                return option.value;
            });
            var shown = [].concat(control.getValue());
            if (chosen.join('\n') !== shown.join('\n')) {
                control.setValue(chosen, true);
                name(control, label, value);
            }
        });
    }

    /*
     * Enhances one select box with Tom Select and the accessible additions. The settings of the application are merged
     * over the defaults; its render functions are merged over the default "no results" text.
     */
    function enhance(select, settings) {
        if (select.tomselect || typeof window.TomSelect !== 'function') {
            return select.tomselect || null;
        }
        var own = settings || {};
        var merged = {
            // The title and the name of each remove button follow its entry (name()).
            plugins: select.multiple ? { remove_button: { title: '' } } : {},
            maxOptions: null,
            allowEmptyOption: true,
            create: false
        };
        Object.keys(own).forEach(function (key) {
            merged[key] = own[key];
        });
        merged.render = {
            no_results: function () {
                return '<div class="no-results">' + escape(text('noResults')) + '</div>';
            }
        };
        Object.keys(own.render || {}).forEach(function (key) {
            merged.render[key] = own.render[key];
        });
        var control = new window.TomSelect(select, merged);
        instances.add(control);
        describe(select, control);
        return control;
    }

    function resync(select) {
        // destroy() would bring back the options of the first page load, so the control drops its options and reads
        // the swapped ones and the chosen value from the select again, without a change event.
        select.tomselect.clearOptions(function () {
            return false;
        });
        select.tomselect.sync();
        select.tomselect.trigger('sync');
    }

    function sweep() {
        instances.forEach(function (control) {
            if (!control.input.isConnected) {
                // The select is detached, so restoring its first options does no harm. The message element is a
                // sibling of the wrapper, so destroy() leaves it; it goes with the control.
                var error = document.getElementById(control.inputId + '-ts-error');
                if (error) {
                    error.remove();
                }
                control.destroy();
                instances.delete(control);
            }
        });
    }

    function automatic(select) {
        if (entries(select) > threshold && select.dataset.searchable !== 'false') {
            enhance(select);
        }
    }

    function scan(root) {
        sweep();
        if (root.matches('select') && root.tomselect) {
            resync(root);
            return;
        }
        if (root.matches('select')) {
            automatic(root);
        }
        root.querySelectorAll('select').forEach(automatic);
    }

    api.enhance = enhance;

    if (config.auto === 'false') {
        return;
    }
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', function () {
            scan(document.body);
        });
    } else {
        scan(document.body);
    }
    document.addEventListener('htmx:after:settle', function (event) {
        if (event.target instanceof Element) {
            scan(event.target);
        }
    });
})();
