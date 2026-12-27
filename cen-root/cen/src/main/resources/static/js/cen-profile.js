/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * The profile pages of Core Earth News (ADR-064, ADR-065, WCAG 4.1.3). HTMX replaces the results of the profile list;
 * this script announces the number of the profiles found (data-announce) through the shared messages
 * (/torg/js/messages.js, ADR-024). Without this script, the list works as a plain form.
 */
document.addEventListener('htmx:after:swap', () => {
    const results = document.getElementById('torg-up-results');
    if (results) {
        window.TorgMessages.announce(results.dataset.announce);
    }
});
