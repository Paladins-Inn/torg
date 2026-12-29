<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.GallerySectionViewModel section
@param String galleryId

<section class="card border-0 shadow-sm mb-3">
    <div class="card-body">
        <h2 class="h5 card-title mb-3">${section.title()}</h2>
        <div class="row row-cols-2 row-cols-sm-3 row-cols-md-4 row-cols-xl-6 g-3" data-image-gallery="${galleryId}">
            @for(int i = 0; i < section.images().size(); i++)
                !{var image = section.images().get(i);}
                <div class="col">
                    <button type="button" class="btn p-0 border-0 w-100 position-relative image-gallery-item"
                            data-bs-toggle="modal" data-bs-target="#imageLightbox-${galleryId}"
                            data-gallery-index="${i}">
                        <img src="${image.url()}" alt="${image.altText()}" loading="lazy"
                             class="img-fluid rounded image-gallery-thumb">
                        <i class="bi bi-zoom-in image-gallery-zoom" aria-hidden="true"></i>
                    </button>
                </div>
            @endfor
        </div>
    </div>
</section>
