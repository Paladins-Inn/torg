/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * Searchable select boxes (ADR-034). Tom Select enhances every select box with more than THRESHOLD entries (options
 * with a value), at load and in content that htmx swaps in; shorter select boxes stay native, and so does every select
 * box with the attribute data-searchable="false", for example the hour of a time. The original select keeps
 * its name, its hx-* attributes, and its value, and Tom Select sends its change event, so forms and htmx triggers keep
 * working. When htmx swaps the options of an enhanced select (for example the notes after a new date), the control
 * reads them again; a control whose select left the page is destroyed.
 *
 * The script adds what the accessibility concept asks for: the chosen entry and the description of the select on the
 * search field, the required state, the invalid state and the visible message of a refused form submission (with
 * the focus on the control if it is the first refused field), a hint, a polite status with the number of matching
 * entries, and names for the remove buttons. The texts come from the data attributes of this script tag. Without
 * JavaScript or without Tom Select, the native select boxes keep working. htmx may run the script again when it
 * restores the history, so it registers itself only once.
 */
(function () {
    'use strict';

    if (window.dcisSearchableSelects) {
        return;
    }

    var THRESHOLD = 20;
    var instances = new Set();
    var script = document.currentScript;
    var texts = script ? script.dataset : {};
    /** The registration of this script; the UI tests read the live controls from it. */
    window.dcisSearchableSelects = { instances: instances };

    function text(name, value) {
        return (texts[name] || '').replace('{0}', value === undefined ? '' : String(value));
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
        // The remove button of a select with several choices is the last child; the entry is the text before it.
        return (item.querySelector('.remove') && item.firstChild ? item.firstChild.textContent : item.textContent)
            .trim();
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

        setIds(input, 'aria-describedby', [hint.id].concat(ids(select, 'aria-describedby')));
        setIds(input, 'aria-controls', ids(input, 'aria-controls').concat(ids(select, 'aria-controls')));
        if (select.required) {
            input.setAttribute('aria-required', 'true');
        }
        // A select that the server marked as invalid keeps the mark on its control; the server shows the message.
        mark(select.getAttribute('aria-invalid') === 'true' || select.classList.contains('is-invalid'));
        name(control, label, value);

        control.on('type', function (query) {
            status.textContent = query ? text('results', control.currentResults.items.length) : '';
        });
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

    function enhance(select) {
        if (select.tomselect || typeof window.TomSelect !== 'function' || entries(select) <= THRESHOLD
            || select.dataset.searchable === 'false') {
            return;
        }
        var control = new window.TomSelect(select, {
            // The title and the name of each remove button follow its entry (name()).
            plugins: select.multiple ? { remove_button: { title: '' } } : {},
            maxOptions: null,
            allowEmptyOption: true,
            create: false,
            render: {
                no_results: function () {
                    return '<div class="no-results">' + escape(text('noResults')) + '</div>';
                }
            }
        });
        instances.add(control);
        describe(select, control);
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

    function scan(root) {
        sweep();
        if (root.matches('select') && root.tomselect) {
            resync(root);
            return;
        }
        if (root.matches('select')) {
            enhance(root);
        }
        root.querySelectorAll('select').forEach(enhance);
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
