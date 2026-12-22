<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.DebriefListView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("debrief.list.title"), content = @`
    <h1 class="h4 mb-4"><i class="bi bi-journal-check me-2" aria-hidden="true"></i>${t.text("debrief.list.heading")}</h1>
    @if(view.mayIncludeDeleted())
        <form method="get" action="${view.frame().url("/debriefs")}" class="d-flex gap-3 align-items-end mb-4">
            <div class="form-check">
                <input class="form-check-input" id="filter-deleted" name="includeDeleted" type="checkbox" value="true" checked="${view.includeDeleted()}">
                <label class="form-check-label" for="filter-deleted">${t.text("filter.include-deleted")}</label>
            </div>
            <button type="submit" class="btn btn-primary btn-sm"><i class="bi bi-search me-1" aria-hidden="true"></i>${t.text("list.filter.search")}</button>
        </form>
    @endif
    @if(view.rows().isEmpty())
        <p class="text-muted">${t.text("debrief.list.empty")}</p>
    @else
        <div class="table-responsive">
            <table class="table table-sm align-middle">
                <caption class="visually-hidden">${t.text("debrief.list.heading")}</caption>
                <thead>
                <tr>
                    <th scope="col">${t.text("debrief.briefing")}</th>
                    <th scope="col">${t.text("briefing.date")}</th>
                    <th scope="col">${t.text("debrief.success")}</th>
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr class="${row.deleted() ? "text-muted" : ""}">
                        <th scope="row"><a href="${row.url()}">${row.briefing()}</a>@if(row.deleted()) <span class="badge text-bg-secondary">${t.text("activity.deleted")}</span>@endif
                            @if(row.restorable())
                                <form method="post" action="${row.url()}/restore" class="d-inline">
                                    @if(view.frame().csrf() != null)<input type="hidden" name="${view.frame().csrf().parameterName()}" value="${view.frame().csrf().token()}">@endif
                                    <button type="submit" class="btn btn-sm btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}</button>
                                </form>
                            @endif
                        </th>
                        <td>${row.date()}</td>
                        <td>${row.success()}</td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t)
`)
