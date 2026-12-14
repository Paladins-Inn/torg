/*
 * Progressive enhancement: select boxes marked with data-autosubmit submit their (GET) form on change. Without
 * JavaScript the form keeps its submit button (noscript).
 */
(function () {
    'use strict';

    document.querySelectorAll('select[data-autosubmit]').forEach(function (select) {
        select.addEventListener('change', function () {
            if (select.form) {
                select.form.submit();
            }
        });
    });
})();
