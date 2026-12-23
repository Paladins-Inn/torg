/*
 * Progressive enhancement: select boxes marked with data-autosubmit submit their form on change. Without
 * JavaScript the form keeps its submit button (noscript). The parameter "notice" of a redirect is removed from the
 * address once the page shows the notification, so that a reload does not show it again.
 *
 * Notifications are Bootstrap toasts (ADR-024): the server renders them visible, so they show without JavaScript.
 * Here Bootstrap takes them over: an INFO toast closes itself after its delay (data-bs-delay), a WARNING toast stays,
 * and every toast can be closed by hand. Bootstrap pauses the delay while the pointer or the focus is on the toast.
 * Showing a toast never moves the focus; a closed toast is removed from the page.
 */
(function () {
    'use strict';

    var DEFAULT_DELAY_MS = 6000;

    var url = new URL(window.location.href);
    if (url.searchParams.has('notice')) {
        url.searchParams.delete('notice');
        window.history.replaceState(window.history.state, '', url.pathname + url.search + url.hash);
    }

    function activateToast(el) {
        el.setAttribute('data-toast-init', 'ready');
        if (!window.bootstrap || !window.bootstrap.Toast) {
            return;
        }
        var autoHide = el.getAttribute('data-bs-autohide') === 'true';
        var delayMs = parseInt(el.getAttribute('data-bs-delay') || '0', 10);
        el.addEventListener('hidden.bs.toast', function () {
            var instance = window.bootstrap.Toast.getInstance(el);
            if (instance) {
                instance.dispose();
            }
            if (el.parentNode) {
                el.parentNode.removeChild(el);
            }
        });
        // The server rendered the toast visible; Bootstrap shows it again with its own transition and timer.
        el.classList.remove('show');
        window.bootstrap.Toast.getOrCreateInstance(el, {
            autohide: autoHide,
            delay: autoHide && delayMs > 0 ? delayMs : DEFAULT_DELAY_MS
        }).show();
    }

    document.querySelectorAll('#dcis-toast-container .toast[data-toast-init="pending"]').forEach(activateToast);

    document.querySelectorAll('select[data-autosubmit]').forEach(function (select) {
        select.addEventListener('change', function () {
            if (select.form) {
                select.form.submit();
            }
        });
    });
})();
