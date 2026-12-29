<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The pager of a list (ADR-054), shared by the Torg Codex and the DCIS: a summary, the Bootstrap pagination component
     with the first, the previous, a window of page numbers, the next, and the last page, and an optional page-size
     selector. The parameters use JDK types only, so every application calls it with its own view model and its own
     texts. The links work without JavaScript; with hxTarget, HTMX loads the page into the target instead.

     page          the shown page, starting at 1.
     pages         the number of pages, at least 1.
     links         the page numbers around the shown page and their URLs, in ascending order.
     firstUrl      the URL of the first page; null on the first page. The same for previousUrl, nextUrl, lastUrl.
     summary       the content beside the navigation, for example "Showing 1-100 of 251"; null for none.
     navigation    whether the navigation is shown; a caller hides it for a list with one page.
     label         the accessible name of the navigation.
     firstLabel    the accessible name of the link to the first page; the same for the other three arrow labels.
     pageLabel     the accessible name of a page number, with {0} for the number and {1} for the number of pages.
     hxTarget      the CSS selector of the HTMX target; null for plain links.
     hxSwap        the HTMX swap strategy; null for the default of HTMX.
     hxPushUrl     whether HTMX pushes the URL of the page into the browser history.
     id            the id of the bar; null for none.
     controlId     the prefix of the ids of the links: <controlId>-first, -previous, -next, -last, and -page-<number>;
                   null for links without id. HTMX restores the focus after a swap only on an element with an id, so a
                   caller that swaps the pager with HTMX passes a prefix that is unique on the page (A11Y-18).
     cssClass      the classes of the bar.
     sizeOptions   the page sizes (value to label, in order); null or empty for a fixed page size and no selector.
     selectedSize  the value of the active page size.
     sizeAction    the target of the page-size form (the list without paging parameters).
     stateParams   the query parameters of the list state, repeated as hidden fields of the page-size form.
     sizeId        the id of the page-size select; null for <controlId>-size, or page-size without controlId. It MUST be
                   unique on the page, so a page with several pagers passes a controlId or a sizeId for each of them.
     sizeLabel     the label of the page-size select.
     applyLabel    the button of the page-size form. Without hxTarget it always shows, because no script sends the form;
                   with hxTarget, only without JavaScript.
     sizeNote      a short note beside the selector, for example that "all" shows at most 500 entries; null for none.

     The selector works without the navigation too: a list whose entries all fit on one page passes navigation = false. --%>
@param int page
@param int pages
@param java.util.Map<Integer, String> links
@param String firstUrl = null
@param String previousUrl = null
@param String nextUrl = null
@param String lastUrl = null
@param gg.jte.Content summary = null
@param boolean navigation = true
@param String label
@param String firstLabel
@param String previousLabel
@param String nextLabel
@param String lastLabel
@param String pageLabel
@param String hxTarget = null
@param String hxSwap = null
@param boolean hxPushUrl = false
@param String id = null
@param String controlId = null
@param String cssClass = "card-footer d-flex flex-wrap justify-content-between align-items-center gap-2 py-2"
@param java.util.Map<String, String> sizeOptions = null
@param String selectedSize = null
@param String sizeAction = null
@param java.util.List<java.util.Map.Entry<String, String>> stateParams = java.util.List.of()
@param String sizeId = null
@param String sizeLabel = null
@param String applyLabel = null
@param String sizeNote = null

!{var hx = hxTarget != null;}
!{var swap = hx ? hxSwap : null;}
!{var push = hx && hxPushUrl ? "true" : null;}
!{var ids = controlId != null;}
!{var selectId = sizeId != null ? sizeId : ids ? controlId + "-size" : "page-size";}
<div class="${cssClass}" id="${id}">
    @if(summary != null)
    <span class="small text-muted">
        ${summary}
    </span>
    @endif

    @if(navigation)
    <nav aria-label="${label}">
        <ul class="pagination pagination-sm flex-wrap mb-0">
            @if(previousUrl != null)
                <li class="page-item">
                    <a class="page-link" id="${ids ? controlId + "-first" : null}" href="${firstUrl}" hx-get="${hx ? firstUrl : null}"
                       hx-target="${hxTarget}" hx-swap="${swap}" hx-push-url="${push}" aria-label="${firstLabel}">
                        <i class="bi bi-chevron-double-left" aria-hidden="true"></i>
                    </a>
                </li>
                <li class="page-item">
                    <a class="page-link" id="${ids ? controlId + "-previous" : null}" href="${previousUrl}" hx-get="${hx ? previousUrl : null}"
                       hx-target="${hxTarget}" hx-swap="${swap}" hx-push-url="${push}" aria-label="${previousLabel}">
                        <i class="bi bi-chevron-left" aria-hidden="true"></i>
                    </a>
                </li>
            @else
                <li class="page-item disabled">
                    <span class="page-link" aria-hidden="true"><i class="bi bi-chevron-double-left" aria-hidden="true"></i></span>
                </li>
                <li class="page-item disabled">
                    <span class="page-link" aria-hidden="true"><i class="bi bi-chevron-left" aria-hidden="true"></i></span>
                </li>
            @endif

            @for(var link : links.entrySet())
                !{var linkLabel = pageLabel.replace("{0}", String.valueOf(link.getKey())).replace("{1}", String.valueOf(pages));}
                @if(link.getKey() == page)
                    <li class="page-item active">
                        <a class="page-link" id="${ids ? controlId + "-page-" + link.getKey() : null}" href="${link.getValue()}" aria-current="page"
                           aria-label="${linkLabel}">${link.getKey()}</a>
                    </li>
                @else
                    <li class="page-item">
                        <a class="page-link" id="${ids ? controlId + "-page-" + link.getKey() : null}" href="${link.getValue()}" hx-get="${hx ? link.getValue() : null}" hx-target="${hxTarget}"
                           hx-swap="${swap}" hx-push-url="${push}"
                           aria-label="${linkLabel}">${link.getKey()}</a>
                    </li>
                @endif
            @endfor

            @if(nextUrl != null)
                <li class="page-item">
                    <a class="page-link" id="${ids ? controlId + "-next" : null}" href="${nextUrl}" hx-get="${hx ? nextUrl : null}"
                       hx-target="${hxTarget}" hx-swap="${swap}" hx-push-url="${push}" aria-label="${nextLabel}">
                        <i class="bi bi-chevron-right" aria-hidden="true"></i>
                    </a>
                </li>
                <li class="page-item">
                    <a class="page-link" id="${ids ? controlId + "-last" : null}" href="${lastUrl}" hx-get="${hx ? lastUrl : null}"
                       hx-target="${hxTarget}" hx-swap="${swap}" hx-push-url="${push}" aria-label="${lastLabel}">
                        <i class="bi bi-chevron-double-right" aria-hidden="true"></i>
                    </a>
                </li>
            @else
                <li class="page-item disabled">
                    <span class="page-link" aria-hidden="true"><i class="bi bi-chevron-right" aria-hidden="true"></i></span>
                </li>
                <li class="page-item disabled">
                    <span class="page-link" aria-hidden="true"><i class="bi bi-chevron-double-right" aria-hidden="true"></i></span>
                </li>
            @endif
        </ul>
    </nav>
    @endif

    @if(sizeOptions != null && !sizeOptions.isEmpty())
    <form class="d-flex flex-wrap align-items-center gap-2" action="${sizeAction}" method="get"
          hx-get="${hx ? sizeAction : null}" hx-target="${hxTarget}" hx-swap="${swap}" hx-push-url="${push}"
          hx-trigger="${hx ? "change" : null}">
        @for(var param : stateParams)
            <input type="hidden" name="${param.getKey()}" value="${param.getValue()}">
        @endfor
        <label for="${selectId}" class="small text-muted mb-0">${sizeLabel}</label>
        <select id="${selectId}" name="size" class="form-select form-select-sm w-auto"
                aria-describedby="${sizeNote != null ? selectId + "-note" : null}">
            @for(var option : sizeOptions.entrySet())
                <option value="${option.getKey()}" selected="${option.getKey().equals(selectedSize)}">${option.getValue()}</option>
            @endfor
        </select>
        @if(hx)
        <noscript>
            <button type="submit" class="btn btn-sm btn-outline-secondary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${applyLabel}</button>
        </noscript>
        @else
            <button type="submit" class="btn btn-sm btn-outline-secondary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${applyLabel}</button>
        @endif
        @if(sizeNote != null)
            <span class="small text-muted" id="${selectId}-note">${sizeNote}</span>
        @endif
    </form>
    @endif
</div>
