(function () {
    "use strict";

    function initLightbox(modal) {
        var galleryId = modal.getAttribute("data-image-gallery-source");
        var gallery = document.querySelector('[data-image-gallery="' + galleryId + '"]');
        if (!gallery) {
            return;
        }
        var thumbs = Array.prototype.slice.call(gallery.querySelectorAll(".image-gallery-item"));
        var img = modal.querySelector(".image-lightbox-img");
        var caption = modal.querySelector(".image-lightbox-caption");
        var prevButton = modal.querySelector(".image-lightbox-prev");
        var nextButton = modal.querySelector(".image-lightbox-next");
        var currentIndex = 0;

        function show(index) {
            if (thumbs.length === 0) {
                return;
            }
            currentIndex = (index + thumbs.length) % thumbs.length;
            var thumbImg = thumbs[currentIndex].querySelector("img");
            img.src = thumbImg.src;
            img.alt = thumbImg.alt;
            caption.textContent = thumbImg.alt;
        }

        modal.addEventListener("show.bs.modal", function (event) {
            var trigger = event.relatedTarget;
            var startIndex = 0;
            if (trigger && trigger.hasAttribute("data-gallery-index")) {
                startIndex = parseInt(trigger.getAttribute("data-gallery-index"), 10) || 0;
            }
            show(startIndex);
        });

        prevButton.addEventListener("click", function () {
            show(currentIndex - 1);
        });
        nextButton.addEventListener("click", function () {
            show(currentIndex + 1);
        });
        modal.addEventListener("keydown", function (event) {
            if (event.key === "ArrowLeft") {
                show(currentIndex - 1);
            } else if (event.key === "ArrowRight") {
                show(currentIndex + 1);
            }
        });
    }

    document.querySelectorAll("[data-image-gallery-source]").forEach(initLightbox);
})();
