<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- One arrow of the paging of a history (torg/history/history.jte); without a URL, it is only a sign.

     url     the URL of the page; null at the end of the list.
     id      the id of the link: htmx keeps the focus on it after the swap (A11Y-18).
     target  the CSS selector of the fragment.
     label   the accessible name.
     icon    the icon class. --%>
@param String url
@param String id
@param String target
@param String label
@param String icon

@if(url != null)
    <li class="page-item"><a class="page-link" id="${id}" href="${url}" hx-get="${url}" hx-target="${target}" hx-swap="outerHTML" aria-label="${label}"><i class="bi ${icon}" aria-hidden="true"></i></a></li>
@else
    <li class="page-item disabled"><span class="page-link" aria-hidden="true"><i class="bi ${icon}" aria-hidden="true"></i></span></li>
@endif
