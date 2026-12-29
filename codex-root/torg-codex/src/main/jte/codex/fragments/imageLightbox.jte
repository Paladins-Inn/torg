<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param String galleryId
@param String title

<div class="modal fade" id="imageLightbox-${galleryId}" tabindex="-1"
     aria-labelledby="imageLightboxLabel-${galleryId}" aria-modal="true"
     data-image-gallery-source="${galleryId}">
    <div class="modal-dialog modal-dialog-centered modal-xl">
        <div class="modal-content bg-dark">
            <div class="modal-header border-0">
                <h2 class="modal-title text-white h6" id="imageLightboxLabel-${galleryId}">${title}</h2>
                <button type="button" class="btn-close btn-close-white" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body d-flex align-items-center justify-content-center position-relative p-2">
                <button type="button"
                        class="btn btn-dark position-absolute start-0 top-50 translate-middle-y image-lightbox-prev"
                        aria-label="Previous image">
                    <i class="bi bi-chevron-left fs-3" aria-hidden="true"></i>
                </button>
                <figure class="m-0 text-center">
                    <img src="" alt="" class="image-lightbox-img img-fluid" style="max-height:80vh;">
                    <figcaption class="text-white-50 small mt-2 image-lightbox-caption"></figcaption>
                </figure>
                <button type="button"
                        class="btn btn-dark position-absolute end-0 top-50 translate-middle-y image-lightbox-next"
                        aria-label="Next image">
                    <i class="bi bi-chevron-right fs-3" aria-hidden="true"></i>
                </button>
            </div>
        </div>
    </div>
</div>
