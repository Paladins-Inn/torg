<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The title image at the top of a tile of a mission, a report, or a note to operatives. Nothing is rendered without an
     image. The image is decorative: the title of the tile names the object. --%>
@param String src

@if(src != null)
    <div class="dcis-tile-image card-img-top">
        <img src="${src}" alt="" referrerpolicy="no-referrer" loading="lazy">
    </div>
@endif
