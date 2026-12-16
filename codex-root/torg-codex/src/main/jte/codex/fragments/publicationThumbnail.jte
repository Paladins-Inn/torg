<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param String url = null
@param String fallbackUrl = null
@param String alt = ""
@param String extraClass = ""

<div class="publication-thumbnail${extraClass.isEmpty() ? "" : " " + extraClass}">
    @if(url != null)
        <img class="publication-thumbnail-img"
             src="${url}"
             data-fallback-src="${fallbackUrl}"
             alt="${alt}"
             loading="lazy"
             referrerpolicy="no-referrer">
    @endif
</div>
