<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The pager of a list (ADR-054): the Bootstrap pagination component with the look of the catalog pager of the Torg
     Codex. It shows the first, the previous, a window of page numbers, the next, and the last page. The parameters use
     JDK types only, so every application can call the fragment with its own view model. The links work without
     JavaScript; with hxTarget, HTMX loads the page into the target instead. The summary (for example "Page 2 of 5")
     is always shown; the navigation only if the list has more than one page.

     page          the shown page, starting at 1.
     pages         the number of pages, at least 1.
     links         the page numbers around the shown page and their URLs, in ascending order.
     firstUrl      the URL of the first page; null on the first page.
     previousUrl   the URL of the previous page; null on the first page.
     nextUrl       the URL of the next page; null on the last page.
     lastUrl       the URL of the last page; null on the last page.
     label         the accessible name of the navigation.
     firstLabel    the accessible name of the link to the first page; the same for the other three arrow labels.
     summary       the visible text beside the navigation; null for none.
     hxTarget      the CSS selector of the HTMX target; null for plain links.
     hxSwap        the HTMX swap strategy.
     hxPushUrl     whether HTMX pushes the URL of the page into the browser history.
     cssClass      additional classes of the bar. --%>
@param int page
@param int pages
@param java.util.Map<Integer, String> links
@param String firstUrl = null
@param String previousUrl = null
@param String nextUrl = null
@param String lastUrl = null
@param String label
@param String firstLabel
@param String previousLabel
@param String nextLabel
@param String lastLabel
@param String summary = null
@param String hxTarget = null
@param String hxSwap = "outerHTML"
@param boolean hxPushUrl = false
@param String cssClass = "mt-4"

!{var hx = hxTarget != null;}
!{var swap = hx ? hxSwap : null;}
!{var push = hx && hxPushUrl ? "true" : null;}
<div class="torg-pager d-flex flex-wrap justify-content-between align-items-center gap-2 ${cssClass}">
    @if(summary != null)
        <span class="small text-muted">${summary}</span>
    @endif
    @if(pages > 1)
        <nav aria-label="${label}">
            <ul class="pagination pagination-sm flex-wrap mb-0">
                @if(previousUrl != null)
                    <li class="page-item">
                        <a class="page-link" href="${firstUrl}" hx-get="${hx ? firstUrl : null}" hx-target="${hxTarget}"
                           hx-swap="${swap}" hx-push-url="${push}" aria-label="${firstLabel}">
                            <i class="bi bi-chevron-double-left" aria-hidden="true"></i>
                        </a>
                    </li>
                    <li class="page-item">
                        <a class="page-link" href="${previousUrl}" hx-get="${hx ? previousUrl : null}" hx-target="${hxTarget}"
                           hx-swap="${swap}" hx-push-url="${push}" aria-label="${previousLabel}">
                            <i class="bi bi-chevron-left" aria-hidden="true"></i>
                        </a>
                    </li>
                @else
                    <li class="page-item disabled">
                        <span class="page-link" aria-hidden="true"><i class="bi bi-chevron-double-left"></i></span>
                    </li>
                    <li class="page-item disabled">
                        <span class="page-link" aria-hidden="true"><i class="bi bi-chevron-left"></i></span>
                    </li>
                @endif

                @for(var link : links.entrySet())
                    @if(link.getKey() == page)
                        <li class="page-item active">
                            <a class="page-link" href="${link.getValue()}" aria-current="page">${link.getKey()}</a>
                        </li>
                    @else
                        <li class="page-item">
                            <a class="page-link" href="${link.getValue()}" hx-get="${hx ? link.getValue() : null}"
                               hx-target="${hxTarget}" hx-swap="${swap}" hx-push-url="${push}">${link.getKey()}</a>
                        </li>
                    @endif
                @endfor

                @if(nextUrl != null)
                    <li class="page-item">
                        <a class="page-link" href="${nextUrl}" hx-get="${hx ? nextUrl : null}" hx-target="${hxTarget}"
                           hx-swap="${swap}" hx-push-url="${push}" aria-label="${nextLabel}">
                            <i class="bi bi-chevron-right" aria-hidden="true"></i>
                        </a>
                    </li>
                    <li class="page-item">
                        <a class="page-link" href="${lastUrl}" hx-get="${hx ? lastUrl : null}" hx-target="${hxTarget}"
                           hx-swap="${swap}" hx-push-url="${push}" aria-label="${lastLabel}">
                            <i class="bi bi-chevron-double-right" aria-hidden="true"></i>
                        </a>
                    </li>
                @else
                    <li class="page-item disabled">
                        <span class="page-link" aria-hidden="true"><i class="bi bi-chevron-right"></i></span>
                    </li>
                    <li class="page-item disabled">
                        <span class="page-link" aria-hidden="true"><i class="bi bi-chevron-double-right"></i></span>
                    </li>
                @endif
            </ul>
        </nav>
    @endif
</div>
