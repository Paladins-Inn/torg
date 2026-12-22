<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.Paging paging
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param String hxTarget = null

<nav class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="${t.text("list.paging")}">
    @if(paging.previousUrl() != null)
        <a class="btn btn-outline-secondary btn-sm" href="${paging.previousUrl()}"
           hx-get="${hxTarget == null ? null : paging.previousUrl()}" hx-target="${hxTarget}" hx-swap="${hxTarget == null ? null : "outerHTML"}"><i class="bi bi-chevron-left" aria-hidden="true"></i> ${t.text("list.previous")}</a>
    @else
        <span class="btn btn-outline-secondary btn-sm disabled" aria-disabled="true"><i class="bi bi-chevron-left" aria-hidden="true"></i> ${t.text("list.previous")}</span>
    @endif
    <span>${t.text("list.page-of", paging.page(), paging.pages())}</span>
    @if(paging.nextUrl() != null)
        <a class="btn btn-outline-secondary btn-sm" href="${paging.nextUrl()}"
           hx-get="${hxTarget == null ? null : paging.nextUrl()}" hx-target="${hxTarget}" hx-swap="${hxTarget == null ? null : "outerHTML"}">${t.text("list.next")} <i class="bi bi-chevron-right" aria-hidden="true"></i></a>
    @else
        <span class="btn btn-outline-secondary btn-sm disabled" aria-disabled="true">${t.text("list.next")} <i class="bi bi-chevron-right" aria-hidden="true"></i></span>
    @endif
</nav>
