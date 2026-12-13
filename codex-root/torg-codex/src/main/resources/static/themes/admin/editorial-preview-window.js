/*
 * Separate preview window of the editorial editor (ADR-034). The window only shows the server-rendered, sanitized
 * preview of the draft posted from the editor window; it holds no draft source. Its ownership switches are
 * forwarded to the editor window (same origin only), which re-renders the preview there and refreshes this window.
 * Without an editor window the switches are disabled and a note explains how to refresh.
 */
(function () {
    'use strict';

    var editor = window.opener && !window.opener.closed ? window.opener : null;

    document.querySelectorAll('[data-preview-owned]').forEach(function (toggle) {
        toggle.removeAttribute('form');
        if (!editor) {
            toggle.disabled = true;
        }
    });

    document.addEventListener('change', function (event) {
        var toggle = event.target;
        if (!toggle.matches || !toggle.matches('[data-preview-owned]') || !editor || editor.closed) {
            return;
        }
        var content = document.querySelector('[data-preview-window-content]');
        if (content) {
            content.classList.add('editorial-preview-stale');
        }
        editor.postMessage({ type: 'editorial-preview-owned', value: toggle.value, checked: toggle.checked },
            window.location.origin);
    });
}());
