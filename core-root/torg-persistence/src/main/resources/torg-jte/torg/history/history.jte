<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The history of an object (ADR-053, ADR-066), shared by all applications: a fragment without sidebar, header, and footer,
     loaded with HTMX into a tab or a modal. It shows the filter, the form of a manual entry, the entries, the changed
     values of an entry on request, and the paging. The filter, the form, and the selector of the page size (ADR-054) are optional. The controls have ids, so htmx
     keeps the focus on them when the fragment is swapped (A11Y-18). A native details element opens the changed values, so
     the keyboard and the assistive technology need no script. The page loads /torg/css/history.css. --%>
@param de.paladinsinn.torg.core.persistence.history.web.HistoryView view

!{var t = view.t();}
!{var id = view.id();}
!{var target = "#" + id;}
!{var form = view.form();}
<section id="${id}" class="torg-history" aria-labelledby="${id}-heading">
    <h2 class="h5" id="${id}-heading"><i class="bi bi-clock me-2" aria-hidden="true"></i>${t.text("history.heading")}</h2>

    @if(form != null && !form.errors().isEmpty())
        <div class="alert alert-danger py-2" role="alert" id="${id}-errors" tabindex="-1" autofocus>
            <strong>${t.text("history.errors")}</strong>
            <ul class="mb-0">
                @for(var error : form.errors())
                    @if(error.input() != null)
                        <li><a class="alert-link" href="#${id}-add-${error.input()}" data-torg-error-field="${id}-add-${error.input()}">${error.message()}</a></li>
                    @else
                        <li>${error.message()}</li>
                    @endif
                @endfor
            </ul>
        </div>
    @endif

    @if(view.filter() != null || form != null)
    <div class="torg-history-toolbar d-flex flex-wrap gap-3 align-items-end mb-3">
    @if(view.filter() != null)
    <form method="get" action="${view.url()}" class="d-flex flex-wrap gap-2 align-items-end"
          hx-get="${view.url()}" hx-target="${target}" hx-swap="outerHTML">
        <div>
            <label class="form-label small mb-0" for="${id}-type">${t.text("history.filter.type")}</label>
            <select class="form-select form-select-sm" id="${id}-type" name="type">
                @for(var option : view.filter().types())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
        </div>
        @if(view.filter().mayIncludeDeleted())
            <div class="form-check ms-2">
                <input class="form-check-input" id="${id}-deleted" name="includeDeleted" type="checkbox" value="true" checked="${view.filter().includeDeleted()}">
                <label class="form-check-label small" for="${id}-deleted">${t.text("history.filter.deleted")}</label>
            </div>
        @endif
        <div>
            @if(view.paging().sizes() != null && view.paging().sizes().requested())
                <input type="hidden" name="size" value="${view.paging().sizes().size().value()}">
            @endif
            <button type="submit" class="btn btn-sm btn-outline-secondary" id="${id}-apply"><i class="bi bi-funnel me-1" aria-hidden="true"></i>${t.text("history.filter.apply")}</button>
        </div>
    </form>
    @endif
    @if(form != null)
        !{var typeError = form.error("type");}
        !{var dataError = form.error("data");}
        <form method="post" action="${view.url()}" class="torg-history-add d-flex flex-wrap gap-2 align-items-end"
              hx-post="${view.url()}" hx-target="${target}" hx-swap="outerHTML" aria-labelledby="${id}-add-heading">
            @if(form.csrfName() != null)
                <input type="hidden" name="${form.csrfName()}" value="${form.csrfToken()}">
            @endif
            <h3 class="h6 w-100 mb-0" id="${id}-add-heading">${t.text("history.add.heading")}</h3>
            <div>
                <label class="form-label small mb-0" for="${id}-add-type">${t.text("history.filter.type")}</label>
                <select class="form-select form-select-sm${typeError != null ? " is-invalid" : ""}" id="${id}-add-type" name="${form.typeName()}"
                        aria-invalid="${typeError != null ? "true" : null}" aria-describedby="${typeError != null ? id + "-add-type-error" : null}">
                    @for(var option : form.types())
                        <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                    @endfor
                </select>
                @if(typeError != null)
                    <div class="invalid-feedback d-block" id="${id}-add-type-error">${typeError}</div>
                @endif
            </div>
            <div class="flex-grow-1">
                <label class="form-label small mb-0" for="${id}-add-data">${t.text("history.column.data")}</label>
                <input class="form-control form-control-sm${dataError != null ? " is-invalid" : ""}" id="${id}-add-data" name="data" type="text"
                       maxlength="${form.maxLength()}" value="${form.data()}" autocomplete="off"
                       aria-invalid="${dataError != null ? "true" : null}" aria-describedby="${dataError != null ? id + "-add-data-error" : null}">
                @if(dataError != null)
                    <div class="invalid-feedback d-block" id="${id}-add-data-error">${dataError}</div>
                @endif
            </div>
            <div>
                <button type="submit" class="btn btn-sm btn-primary" id="${id}-add-submit"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${t.text("history.add.submit")}</button>
            </div>
        </form>
    @endif
    </div>
    @endif

    @if(view.rows().isEmpty())
        <p class="text-body-secondary">${t.text("history.empty")}</p>
    @else
        <div class="table-responsive">
            <table class="table table-sm align-middle torg-history-table">
                <caption class="visually-hidden">${t.text("history.heading")}</caption>
                <thead>
                <tr>
                    <th scope="col" class="torg-history-date">${t.text("history.column.date")}</th>
                    <th scope="col" class="torg-history-type">${t.text("history.column.type")}</th>
                    <th scope="col" class="torg-history-author">${t.text("history.column.creator")}</th>
                    <th scope="col">${t.text("history.column.data")}</th>
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr class="${row.deleted() ? "text-decoration-line-through text-body-secondary" : ""}">
                        <td class="torg-history-date" data-label="${t.text("history.column.date")}">${row.date()}</td>
                        <td class="torg-history-type" data-label="${t.text("history.column.type")}">${row.type()}@if(row.badge() != null) <span class="badge text-bg-secondary">${row.badge()}</span>@endif@if(row.deleted()) <span class="badge text-bg-secondary">${t.text("history.deleted")}</span>@endif</td>
                        <td class="torg-history-author" data-label="${t.text("history.column.creator")}" title="${row.author()}">@if(row.author() != null)${row.author()}@else<span aria-hidden="true">–</span><span class="visually-hidden">${t.text("history.none")}</span>@endif</td>
                        <td class="torg-history-text" data-label="${t.text("history.column.data")}">@for(var part : row.parts())@if(part.url() != null)<a href="${part.url()}">${part.text()}</a>@else${part.text()}@endif@endfor@if(row.changesUrl() != null)<details class="torg-history-changes" hx-get="${row.changesUrl()}" hx-trigger="toggle once" hx-target="find div" hx-swap="innerHTML"><summary>${t.text("history.changes")}<span class="visually-hidden"> (${row.date()})</span></summary><div><a href="${row.changesUrl()}">${t.text("history.changes.show")}</a></div></details>@endif</td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif

    !{var paging = view.paging();}
    !{var sizes = paging.sizes();}
    @if(paging.pages() > 1)
        <nav class="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3" aria-label="${t.text("history.heading")}">
            <span class="small text-body-secondary">${t.text("history.page-of", paging.page(), paging.pages())}</span>
            <ul class="pagination pagination-sm mb-0">
                @template.torg.history.pageLink(url = paging.first(), id = id + "-pager-first", target = target, label = t.text("history.first"), icon = "bi-chevron-double-left")
                @template.torg.history.pageLink(url = paging.newer(), id = id + "-pager-previous", target = target, label = t.text("history.newer"), icon = "bi-chevron-left")
                @template.torg.history.pageLink(url = paging.older(), id = id + "-pager-next", target = target, label = t.text("history.older"), icon = "bi-chevron-right")
                @template.torg.history.pageLink(url = paging.last(), id = id + "-pager-last", target = target, label = t.text("history.last"), icon = "bi-chevron-double-right")
            </ul>
        </nav>
    @endif
    !{var sizeId = id + "-pager-size";}
    @if(sizes != null && sizes.isShown())
        <form class="d-flex flex-wrap align-items-center gap-2 mt-3" method="get" action="${view.url()}"
              hx-get="${view.url()}" hx-target="${target}" hx-swap="outerHTML"
              hx-trigger="change">
            @for(var parameter : sizes.state().entrySet())
                <input type="hidden" name="${parameter.getKey()}" value="${parameter.getValue()}">
            @endfor
            <label class="small text-body-secondary" for="${sizeId}">${t.text("history.pager.size")}</label>
            <select class="form-select form-select-sm w-auto" id="${sizeId}" name="size" aria-describedby="${sizes.isCut() ? sizeId + "-note" : null}">
                @for(var value : de.paladinsinn.torg.core.application.paging.PageSize.VALUES)
                    <option value="${value}" selected="${value.equals(sizes.size().value())}">${value.equals("all") ? t.text("history.pager.all") : value}</option>
                @endfor
            </select>
            <noscript><button type="submit" class="btn btn-sm btn-outline-secondary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("history.filter.apply")}</button></noscript>
            @if(sizes.isCut())
                <span class="small text-body-secondary" id="${sizeId}-note">${t.text("history.pager.cut", de.paladinsinn.torg.core.application.paging.PageSize.MAX_LIMIT)}</span>
            @endif
        </form>
    @endif
</section>
