<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The history of a data object (ADR-053): a fragment without sidebar, header, and footer, loaded with HTMX into the
     History tab of the details page and into the History modal of the edit page. --%>
@param de.paladinsinn.torg.dcis.web.model.HistoryView view

!{var t = view.t();}
<section id="dcis-history" class="dcis-history" aria-labelledby="dcis-history-heading">
    <h2 class="h5" id="dcis-history-heading"><i class="bi bi-clock me-2" aria-hidden="true"></i>${t.text("history.heading")}</h2>

    <form method="get" action="${view.url()}" class="row g-2 align-items-end mb-3"
          hx-get="${view.url()}" hx-target="#dcis-history" hx-swap="outerHTML">
        <div class="col-auto">
            <label class="form-label small mb-0" for="dcis-history-type">${t.text("history.filter.type")}</label>
            <select class="form-select form-select-sm" id="dcis-history-type" name="type">
                @for(var option : view.types())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
        </div>
        @if(view.mayIncludeDeleted())
            <div class="col-auto form-check ms-2">
                <input class="form-check-input" id="dcis-history-deleted" name="includeDeleted" type="checkbox" value="true" checked="${view.includeDeleted()}">
                <label class="form-check-label small" for="dcis-history-deleted">${t.text("history.filter.deleted")}</label>
            </div>
        @endif
        <div class="col-auto">
            <button type="submit" class="btn btn-sm btn-outline-secondary">${t.text("history.filter.apply")}</button>
        </div>
    </form>

    @if(view.rows().isEmpty())
        <p class="text-muted">${t.text("history.empty")}</p>
    @else
        <div class="table-responsive">
            <table class="table table-sm align-middle">
                <thead>
                <tr>
                    <th scope="col">${t.text("history.column.date")}</th>
                    <th scope="col">${t.text("history.column.type")}</th>
                    <th scope="col">${t.text("history.column.creator")}</th>
                    <th scope="col">${t.text("history.column.data")}</th>
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr class="${row.deleted() ? "text-decoration-line-through text-muted" : ""}">
                        <td class="text-nowrap">${row.date()}</td>
                        <td>${row.type()}@if(row.deleted()) <span class="badge text-bg-secondary">${t.text("history.deleted")}</span>@endif</td>
                        <td>${row.creator()}</td>
                        <td class="dcis-text">${row.data()}</td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif

    <nav class="d-flex align-items-center gap-2 mb-3" aria-label="${t.text("history.heading")}">
        @if(view.newerUrl() != null)
            <button type="button" class="btn btn-sm btn-outline-secondary" hx-get="${view.newerUrl()}"
                    hx-target="#dcis-history" hx-swap="outerHTML"><i class="bi bi-chevron-left me-1" aria-hidden="true"></i>${t.text("history.newer")}</button>
        @endif
        <span class="small">${t.text("list.page-of", view.page(), view.pages())}</span>
        @if(view.olderUrl() != null)
            <button type="button" class="btn btn-sm btn-outline-secondary" hx-get="${view.olderUrl()}"
                    hx-target="#dcis-history" hx-swap="outerHTML">${t.text("history.older")}<i class="bi bi-chevron-right ms-1" aria-hidden="true"></i></button>
        @endif
    </nav>

    @if(view.mayAdd())
        <form method="post" action="${view.url()}" class="border-top pt-3"
              hx-post="${view.url()}" hx-target="#dcis-history" hx-swap="outerHTML">
            @if(view.csrf() != null)
                <input type="hidden" name="${view.csrf().parameterName()}" value="${view.csrf().token()}">
            @endif
            <h3 class="h6">${t.text("history.add.heading")}</h3>
            @if(!view.errors().isEmpty())
                <div class="alert alert-danger py-2" role="alert">
                    <ul class="mb-0">
                        @for(var error : view.errors())
                            <li>${error}</li>
                        @endfor
                    </ul>
                </div>
            @endif
            <div class="row g-2 align-items-end">
                <div class="col-auto">
                    <label class="form-label small mb-0" for="dcis-history-add-type">${t.text("history.filter.type")}</label>
                    <select class="form-select form-select-sm" id="dcis-history-add-type" name="type">
                        @for(var option : view.addTypes())
                            <option value="${option.value()}">${option.label()}</option>
                        @endfor
                    </select>
                </div>
                <div class="col">
                    <label class="form-label small mb-0" for="dcis-history-add-data">${t.text("history.column.data")}</label>
                    <input class="form-control form-control-sm" id="dcis-history-add-data" name="data" type="text" maxlength="5000" value="${view.data()}">
                </div>
                <div class="col-auto">
                    <button type="submit" class="btn btn-sm btn-primary">${t.text("history.add.submit")}</button>
                </div>
            </div>
        </form>
    @endif
</section>
