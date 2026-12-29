/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * The check box in the header of the work list of Core Earth News (ADR-065): it selects every article of the shown page and
 * shows whether all, some, or none of them are selected. Without this script it stays hidden, and the check boxes of the rows
 * work on their own.
 */
(() => {
    const all = document.getElementById('cen-select-all');
    if (!all) {
        return;
    }
    const rows = [...document.querySelectorAll('[data-cen-work-list] input[name="article"]')];
    const show = () => {
        const selected = rows.filter(row => row.checked).length;
        all.checked = selected === rows.length;
        all.indeterminate = selected > 0 && selected < rows.length;
    };
    all.addEventListener('change', () => {
        rows.forEach(row => {
            row.checked = all.checked;
        });
        show();
    });
    rows.forEach(row => row.addEventListener('change', show));
    // The browser restores the check boxes of the rows after the way back.
    window.addEventListener('pageshow', show);
    show();
    all.hidden = false;
})();
