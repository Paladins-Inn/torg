/*
 * Progressive enhancement: select boxes marked with data-autosubmit submit their form on change. Without
 * JavaScript the form keeps its submit button (noscript). The parameter "notice" of a redirect to the home page is
 * removed from the address once the page shows the notification, so that a reload does not show it again.
 */
(function () {
    'use strict';

    var url = new URL(window.location.href);
    if (url.searchParams.has('notice')) {
        url.searchParams.delete('notice');
        window.history.replaceState(window.history.state, '', url.pathname + url.search + url.hash);
    }

    document.querySelectorAll('select[data-autosubmit]').forEach(function (select) {
        select.addEventListener('change', function () {
            if (select.form) {
                select.form.submit();
            }
        });
    });
})();
