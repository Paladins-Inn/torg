<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The title image at the top of the detail page of a mission, a report, or a note to operatives. Nothing is rendered
     without an image. The image is decorative: the heading of the page names the object. --%>
@param String src

@if(src != null)
    <div class="dcis-title-image mb-4">
        <img src="${src}" alt="" referrerpolicy="no-referrer">
    </div>
@endif
