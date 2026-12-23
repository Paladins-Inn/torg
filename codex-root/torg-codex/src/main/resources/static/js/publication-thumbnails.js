(function () {
    "use strict";

    function initThumbnail(img) {
        var frame = img.closest(".publication-thumbnail");
        if (!frame) {
            return;
        }

        function markLoaded() {
            frame.classList.add("is-loaded");
        }

        function handleError() {
            var fallback = img.getAttribute("data-fallback-src");
            img.removeAttribute("data-fallback-src");
            if (fallback) {
                img.src = fallback;
            } else {
                frame.classList.remove("is-loaded");
            }
        }

        img.addEventListener("load", function () {
            if (img.naturalWidth > 0) {
                markLoaded();
            } else {
                handleError();
            }
        });

        img.addEventListener("error", handleError);

        if (img.complete) {
            if (img.naturalWidth > 0) {
                markLoaded();
            } else {
                handleError();
            }
        }
    }

    function initAll(root) {
        var scope = root && root.querySelectorAll ? root : document;
        var images = scope.querySelectorAll(".publication-thumbnail .publication-thumbnail-img");
        for (var i = 0; i < images.length; i++) {
            initThumbnail(images[i]);
        }
    }

    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", function () {
            initAll(document);
        });
    } else {
        initAll(document);
    }

    // htmx replaces the publication overview tiles on search and filter changes.
    // htmx fires htmx:after:swap also when nothing was swapped (swap "none", for example after an error response).
    document.addEventListener("htmx:after:swap", function (event) {
        var ctx = event.detail && event.detail.ctx;
        if (!ctx || String(ctx.swap || "").trim().split(/\s+/)[0] === "none"
            || (ctx.response && ctx.response.status >= 400)) {
            return;
        }
        initAll(ctx.target ? ctx.target : document);
    });
})();
