<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.PaginationViewModel pagination

<div class="card-footer d-flex flex-wrap justify-content-between align-items-center gap-2 py-2" id="catalog-pagination">
    <span class="small text-muted">
        Showing <strong>${pagination.from()}&ndash;${pagination.to()}</strong> of <strong>${pagination.total()}</strong>
    </span>

    <nav aria-label="Pagination">
        <ul class="pagination pagination-sm flex-wrap mb-0">
            @if(pagination.firstUrl() != null)
                <li class="page-item">
                    <a class="page-link" href="${pagination.firstUrl()}" hx-get="${pagination.firstUrl()}"
                       hx-target="#catalog-results" hx-push-url="true" aria-label="First page">
                        <i class="bi bi-chevron-double-left" aria-hidden="true"></i>
                    </a>
                </li>
                <li class="page-item">
                    <a class="page-link" href="${pagination.previousUrl()}" hx-get="${pagination.previousUrl()}"
                       hx-target="#catalog-results" hx-push-url="true" aria-label="Previous page">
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

            @for(var link : pagination.pageLinks())
                @if(link.current())
                    <li class="page-item active">
                        <a class="page-link" href="${link.url()}" aria-current="page"
                           aria-label="Page ${link.number()} of ${pagination.totalPages()}">${link.number()}</a>
                    </li>
                @else
                    <li class="page-item">
                        <a class="page-link" href="${link.url()}" hx-get="${link.url()}" hx-target="#catalog-results"
                           hx-push-url="true"
                           aria-label="Page ${link.number()} of ${pagination.totalPages()}">${link.number()}</a>
                    </li>
                @endif
            @endfor

            @if(pagination.nextUrl() != null)
                <li class="page-item">
                    <a class="page-link" href="${pagination.nextUrl()}" hx-get="${pagination.nextUrl()}"
                       hx-target="#catalog-results" hx-push-url="true" aria-label="Next page">
                        <i class="bi bi-chevron-right" aria-hidden="true"></i>
                    </a>
                </li>
                <li class="page-item">
                    <a class="page-link" href="${pagination.lastUrl()}" hx-get="${pagination.lastUrl()}"
                       hx-target="#catalog-results" hx-push-url="true" aria-label="Last page">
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

    <form class="d-flex align-items-center gap-2" action="${pagination.actionPath()}" method="get"
          hx-get="${pagination.actionPath()}" hx-target="#catalog-results" hx-push-url="true" hx-trigger="change">
        @for(var param : pagination.stateParams())
            <input type="hidden" name="${param.name()}" value="${param.value()}">
        @endfor
        <label for="catalog-page-size" class="small text-muted mb-0">Entries per page</label>
        <select id="catalog-page-size" name="size" class="form-select form-select-sm w-auto">
            @for(var option : pagination.sizeOptions())
                <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
            @endfor
        </select>
        <noscript>
            <button type="submit" class="btn btn-sm btn-outline-secondary">Apply</button>
        </noscript>
    </form>
</div>
