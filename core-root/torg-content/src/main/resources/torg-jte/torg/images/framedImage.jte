<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A stored image in a use with its framing (ADR-042): a box with the aspect ratio of the use that shows the region of
     the framing. The browser loads the original image; the styles come from ImageRendition.of(image, aspect).

     rendition  the styles of the use.
     src        the address of the image, for example the context path and ImageUrls.urlOf(id).
     alt        the alternative text; empty for a decorative image.
     boxClass   further classes of the box. --%>
@param de.paladinsinn.torg.core.content.image.web.ImageRendition rendition
@param String src
@param String alt
@param String boxClass = null

<div class="torg-framed-image${boxClass != null ? " " + boxClass : ""}" style="${rendition.boxStyle()}">
    <img src="${src}" alt="${alt}" style="${rendition.imageStyle()}" loading="lazy" referrerpolicy="no-referrer">
</div>
