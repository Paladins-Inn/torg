<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.MissionListView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("mission.list.title"), content = @`
    <div class="d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-map me-2" aria-hidden="true"></i>${t.text("mission.list.heading")}</h1>
        @if(view.canCreate())
            <a class="btn btn-primary btn-sm" href="${view.frame().url("/missions/new")}"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${t.text("mission.action.new")}</a>
        @endif
    </div>

    <form method="get" action="${view.frame().url("/missions")}" class="row g-2 align-items-end mb-4">
        <div class="col-12 col-md-6">
            <label class="form-label" for="filter-q">${t.text("list.filter.name")}</label>
            <input class="form-control" id="filter-q" name="q" type="text" value="${view.q()}">
        </div>
        @if(view.mayIncludeDeleted())
            <div class="col-12 col-md-4">
                <div class="form-check">
                    <input class="form-check-input" id="filter-deleted" name="includeDeleted" type="checkbox" value="true" checked="${view.includeDeleted()}">
                    <label class="form-check-label" for="filter-deleted">${t.text("filter.include-deleted")}</label>
                </div>
            </div>
        @endif
        <div class="col-12 d-flex gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-search me-1" aria-hidden="true"></i>${t.text("list.filter.search")}</button>
            <a class="btn btn-outline-secondary" href="${view.frame().url("/missions")}">${t.text("list.filter.reset")}</a>
        </div>
    </form>

    @if(view.rows().isEmpty())
        <p class="text-muted">${t.text("mission.list.empty")}</p>
    @else
        <div class="table-responsive">
            <table class="table table-sm align-middle">
                <caption class="visually-hidden">${t.text("mission.list.heading")}</caption>
                <thead>
                <tr>
                    <th scope="col">${t.text("mission.name")}</th>
                    <th scope="col">${t.text("mission.start")}</th>
                    <th scope="col">${t.text("mission.factions")}</th>
                    <th scope="col">${t.text("mission.state")}</th>
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr class="${row.deleted() ? "text-muted" : ""}">
                        <th scope="row"><a href="${row.url()}">${row.name()}</a></th>
                        <td>${row.start()}</td>
                        <td>${row.factions()}</td>
                        <td>
                            @if(row.published())<span class="badge text-bg-success">${t.text("mission.published")}</span>@else<span class="badge text-bg-secondary">${t.text("mission.draft")}</span>@endif
                            @if(row.deleted())<span class="badge text-bg-secondary">${t.text("activity.deleted")}</span>@endif
                            @if(row.deleted() && view.mayIncludeDeleted())
                                <form method="post" action="${row.url()}/restore" class="d-inline">
                                    @if(view.frame().csrf() != null)<input type="hidden" name="${view.frame().csrf().parameterName()}" value="${view.frame().csrf().token()}">@endif
                                    <button type="submit" class="btn btn-sm btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}</button>
                                </form>
                            @endif
                        </td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t)
`)
