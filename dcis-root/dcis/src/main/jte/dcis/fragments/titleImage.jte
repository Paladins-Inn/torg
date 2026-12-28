<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The title image at the top of the detail page of a mission, a report, a note to operatives, or a decision point.
     Nothing is rendered without an image. An uploaded image shows the region of its focal point or frame (ADR-042). The
     image is decorative: the heading of the page names the object. --%>
@param de.paladinsinn.torg.core.content.image.web.FramedImage image

@if(image != null)
    !{var rendition = image.rendition(de.paladinsinn.torg.dcis.web.model.ImageUse.TITLE.aspect());}
    @if(rendition != null)
        @template.torg.images.framedImage(rendition = rendition, src = image.src(), alt = "", boxClass = "dcis-title-image mb-4")
    @else
        <div class="dcis-title-image mb-4">
            <img src="${image.src()}" alt="" referrerpolicy="no-referrer">
        </div>
    @endif
@endif
