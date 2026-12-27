<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The pager of a list of the profile pages (ADR-064): the summary and the links to the previous and the next page.
     The links work without JavaScript; with hxTarget, HTMX loads the page into the target instead. The links then have
     ids derived from the target (<target>-previous and <target>-next), so htmx keeps the focus on the used link after
     the swap (A11Y-18).

     paging    the pager.
     hxTarget  the CSS selector of the HTMX target; null for plain links.
     t         the texts. --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.Paging paging
@param String hxTarget = null
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t

!{var prefix = hxTarget != null && hxTarget.startsWith("#") ? hxTarget.substring(1) : null;}

<nav class="d-flex flex-wrap align-items-center gap-2 mt-3" aria-label="${t.text("user-profile.paging.label")}">
    <span class="text-body-secondary">${t.text("user-profile.paging.summary", paging.page(), paging.pages(), paging.total())}</span>
    @if(paging.pages() > 1)
        <ul class="pagination pagination-sm mb-0">
            <li class="page-item${paging.previousUrl() == null ? " disabled" : ""}">
                @if(paging.previousUrl() != null)
                    <a class="page-link" id="${prefix != null ? prefix + "-previous" : null}" href="${paging.previousUrl()}" rel="prev" hx-get="${hxTarget == null ? null : paging.previousUrl()}"
                       hx-target="${hxTarget}" hx-swap="${hxTarget == null ? null : "outerHTML"}">${t.text("user-profile.paging.previous")}</a>
                @else
                    <span class="page-link" aria-disabled="true">${t.text("user-profile.paging.previous")}</span>
                @endif
            </li>
            <li class="page-item${paging.nextUrl() == null ? " disabled" : ""}">
                @if(paging.nextUrl() != null)
                    <a class="page-link" id="${prefix != null ? prefix + "-next" : null}" href="${paging.nextUrl()}" rel="next" hx-get="${hxTarget == null ? null : paging.nextUrl()}"
                       hx-target="${hxTarget}" hx-swap="${hxTarget == null ? null : "outerHTML"}">${t.text("user-profile.paging.next")}</a>
                @else
                    <span class="page-link" aria-disabled="true">${t.text("user-profile.paging.next")}</span>
                @endif
            </li>
        </ul>
    @endif
</nav>
