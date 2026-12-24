/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * The period picker of the mission form (ADR-044). The fieldset [data-period-picker] holds three number fields
 * (periodMonths, periodWeeks, periodDays), the quick pick buttons [data-period-quick] (hidden without JavaScript), and
 * the text [data-period-end] with the end of the mission. The end is the start (the date field named by data-start)
 * plus the months, then plus seven days per week and the days, like java.time.LocalDate#plus(Period); a day that the
 * target month lacks becomes its last day. The text follows every input; a change, and every quick pick, announces
 * it through the one live region of the layout (window.dcis.announce). Without JavaScript the three fields work alone,
 * and the server shows the end after saving.
 */
(function () {
    'use strict';

    var DAYS_PER_WEEK = 7;

    function count(field) {
        if (!field || field.value.trim() === '') {
            return 0;
        }
        var value = Number(field.value);
        return Number.isInteger(value) && value >= 0 ? value : NaN;
    }

    /** The end as UTC date, or null if the start is missing or the period is empty or invalid. */
    function end(startValue, months, weeks, days) {
        var match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(startValue || '');
        var total = days + weeks * DAYS_PER_WEEK;
        if (!match || isNaN(months) || isNaN(total) || months + total === 0) {
            return null;
        }
        var monthIndex = Number(match[1]) * 12 + Number(match[2]) - 1 + months;
        var year = Math.floor(monthIndex / 12);
        var month = monthIndex % 12;
        var lastDay = new Date(Date.UTC(year, month + 1, 0)).getUTCDate();
        var day = Math.min(Number(match[3]), lastDay);
        return new Date(Date.UTC(year, month, day + total));
    }

    function setup(picker) {
        if (picker.dataset.periodReady) {
            return;
        }
        picker.dataset.periodReady = 'true';
        var fields = {
            months: picker.querySelector('[name="periodMonths"]'),
            weeks: picker.querySelector('[name="periodWeeks"]'),
            days: picker.querySelector('[name="periodDays"]')
        };
        var start = document.getElementById(picker.dataset.start);
        var output = picker.querySelector('[data-period-end]');
        var language = document.documentElement.lang || undefined;
        var format = new Intl.DateTimeFormat(language, { dateStyle: 'medium', timeZone: 'UTC' });

        function text() {
            var date = end(start ? start.value : '', count(fields.months), count(fields.weeks), count(fields.days));
            return date === null ? output.dataset.unknown : output.dataset.template.replace('{0}', format.format(date));
        }

        function update(announce) {
            output.textContent = text();
            if (announce && window.dcis && typeof window.dcis.announce === 'function') {
                window.dcis.announce(output.textContent);
            }
        }

        [fields.months, fields.weeks, fields.days, start].forEach(function (field) {
            if (field) {
                field.addEventListener('input', function () { update(false); });
                field.addEventListener('change', function () { update(true); });
            }
        });
        picker.querySelectorAll('[data-period-quick]').forEach(function (button) {
            button.hidden = false;
            button.addEventListener('click', function () {
                fields.months.value = button.dataset.months;
                fields.weeks.value = button.dataset.weeks;
                fields.days.value = button.dataset.days;
                update(true);
            });
        });
        update(false);
    }

    function init() {
        document.querySelectorAll('[data-period-picker]').forEach(setup);
    }

    /* The UI tests read the calculation from here. */
    window.dcisPeriodPicker = { end: end };

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
