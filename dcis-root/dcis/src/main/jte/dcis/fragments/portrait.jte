<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The portrait of an operative (ADR-042): an uploaded portrait shows the region of its focal point or frame, an
     external one fills the box, and an operative without portrait shows a placeholder.

     image     the portrait; null for none.
     alt       the alternative text; the framing never changes it.
     use       the use, which gives the aspect ratio.
     cssClass  the class of the box: dcis-portrait-thumb or dcis-portrait-large. --%>
@param de.paladinsinn.torg.core.content.image.web.FramedImage image
@param String alt
@param de.paladinsinn.torg.dcis.web.model.ImageUse use
@param String cssClass

!{var rendition = image == null ? null : image.rendition(use.aspect());}
@if(rendition != null)
    @template.torg.images.framedImage(rendition = rendition, src = image.src(), alt = alt, boxClass = "dcis-portrait " + cssClass)
@else
    <div class="dcis-portrait ${cssClass}">
        @if(image != null)
            <img src="${image.src()}" alt="${alt}" referrerpolicy="no-referrer" loading="lazy">
        @else
            <i class="bi bi-person-badge" aria-hidden="true"></i>
        @endif
    </div>
@endif
