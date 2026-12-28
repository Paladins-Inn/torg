<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The title image at the top of a tile of a mission, a report, a note to operatives, or a decision point. Nothing is
     rendered without an image. An uploaded image shows the region of its focal point or frame (ADR-042). The image is
     decorative: the title of the tile names the object. --%>
@param de.paladinsinn.torg.core.content.image.web.FramedImage image

@if(image != null)
    !{var rendition = image.rendition(de.paladinsinn.torg.dcis.web.model.ImageUse.TILE.aspect());}
    @if(rendition != null)
        @template.torg.images.framedImage(rendition = rendition, src = image.src(), alt = "", boxClass = "dcis-tile-image card-img-top")
    @else
        <div class="dcis-tile-image card-img-top">
            <img src="${image.src()}" alt="" referrerpolicy="no-referrer" loading="lazy">
        </div>
    @endif
@endif
