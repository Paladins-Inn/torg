<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The pager of a list of the profile pages (ADR-064): the summary and the links to the previous and the next page.
     The links work without JavaScript; with hxTarget, HTMX loads the page into the target instead. The links then have
     ids derived from the target (<target>-previous and <target>-next), so htmx keeps the focus on the used link after
     the swap (A11Y-18). The selector of the page size (ADR-054) shows also for a single page; it is a GET form that leads
     to the first page and keeps the filter and the view. Its button shows where no script sends the form.

     paging    the pager.
     hxTarget  the CSS selector of the HTMX target; null for plain links.
     t         the texts. --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.Paging paging
@param String hxTarget = null
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t

!{var prefix = hxTarget != null && hxTarget.startsWith("#") ? hxTarget.substring(1) : null;}
!{var sizeId = (prefix != null ? prefix : "torg-up") + "-size";}

<div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
<nav class="d-flex flex-wrap align-items-center gap-2" aria-label="${t.text("user-profile.paging.label")}">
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
@if(paging.sizes() != null && paging.sizes().isShown())
    <form class="d-flex flex-wrap align-items-center gap-2" method="get" action="${paging.action()}"
          hx-get="${hxTarget == null ? null : paging.action()}" hx-target="${hxTarget}" hx-swap="${hxTarget == null ? null : "outerHTML"}"
          hx-push-url="${hxTarget == null ? null : "true"}" hx-trigger="${hxTarget == null ? null : "change"}">
        @for(var parameter : paging.sizes().state().entrySet())
            <input type="hidden" name="${parameter.getKey()}" value="${parameter.getValue()}">
        @endfor
        <label class="small text-body-secondary" for="${sizeId}">${t.text("user-profile.paging.size")}</label>
        <select class="form-select form-select-sm w-auto" id="${sizeId}" name="size" aria-describedby="${paging.sizes().isCut() ? sizeId + "-note" : null}">
            @for(var value : de.paladinsinn.torg.core.application.paging.PageSize.VALUES)
                <option value="${value}" selected="${value.equals(paging.sizes().size().value())}">${value.equals("all") ? t.text("user-profile.paging.all") : value}</option>
            @endfor
        </select>
        @if(hxTarget == null)
            <button type="submit" class="btn btn-sm btn-outline-secondary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("user-profile.paging.apply")}</button>
        @else
            <noscript><button type="submit" class="btn btn-sm btn-outline-secondary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("user-profile.paging.apply")}</button></noscript>
        @endif
        @if(paging.sizes().isCut())
            <span class="small text-body-secondary" id="${sizeId}-note">${t.text("user-profile.paging.cut", de.paladinsinn.torg.core.application.paging.PageSize.MAX_LIMIT)}</span>
        @endif
    </form>
@endif
</div>
