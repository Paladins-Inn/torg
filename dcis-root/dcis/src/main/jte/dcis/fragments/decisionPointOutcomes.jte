<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The filtered, paged rows of the debriefs and reports of a decision point, or their operatives (ADR-062). The filter
     form and the pager swap the list in place with HTMX; without JavaScript they load the detail page with the tab
     open. For the operatives, the success level filters the level of the operative itself (decision F28). --%>
@param de.paladinsinn.torg.dcis.web.model.OutcomeListView view

!{var t = view.t();}
!{var prefix = view.id();}
<div id="${view.id()}" data-announce="${t.text("decision-point.entries.found", view.paging().total())}">
    <form method="get" action="${view.action()}" class="row g-2 align-items-end mb-3"
          hx-get="${view.action()}" hx-target="#${view.id()}" hx-swap="outerHTML">
        <div class="col-12 col-md-3">
            <label class="form-label" for="${prefix}-outcome">${view.operatives() ? t.text("decision-point.filter.operative-success") : t.text("decision-point.filter.outcome")}</label>
            <select class="form-select" id="${prefix}-outcome" name="outcome">
                @for(var option : view.outcomes())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
        </div>
        <div class="col-12 col-md-3">
            <label class="form-label" for="${prefix}-source">${t.text("decision-point.filter.source")}</label>
            <select class="form-select" id="${prefix}-source" name="source">
                @for(var option : view.sources())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
        </div>
        <div class="col-12 col-md-4">
            <label class="form-label" for="${prefix}-target">${t.text("decision-point.filter.target")}</label>
            <select class="form-select" id="${prefix}-target" name="target">
                @for(var group : view.targets())
                    @if(group.label() == null)
                        @for(var option : group.options())
                            <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                        @endfor
                    @elseif(!group.options().isEmpty())
                        <optgroup label="${group.label()}">
                            @for(var option : group.options())
                                <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                            @endfor
                        </optgroup>
                    @endif
                @endfor
            </select>
        </div>
        <div class="col-12 col-md-2">
            <button type="submit" class="btn btn-primary w-100"><i class="bi bi-funnel me-1" aria-hidden="true"></i>${t.text("decision-point.filter.apply")}</button>
        </div>
    </form>

    @if(view.paging().total() == 0)
        <p class="text-muted">${view.operatives() ? t.text("decision-point.operatives.empty") : t.text("decision-point.rows.empty")}</p>
    @elseif(view.operatives())
        <div class="table-responsive">
            <table class="table table-sm align-middle">
                <caption class="visually-hidden">${t.text("decision-point.tab.operatives")}</caption>
                <thead><tr>
                    <th scope="col">${t.text("decision-point.column.operative")}</th>
                    <th scope="col">${t.text("decision-point.column.faction")}</th>
                    <th scope="col">${t.text("decision-point.column.operative-success")}</th>
                    <th scope="col">${t.text("decision-point.column.row")}</th>
                    <th scope="col">${t.text("decision-point.column.date")}</th>
                </tr></thead>
                <tbody>
                    @for(var member : view.members())
                        <tr>
                            <td><a href="${member.url()}">${member.name()}</a></td>
                            <td>${member.faction()}</td>
                            <td>${member.success()}</td>
                            <td><a href="${member.rowUrl()}">${member.row()}</a></td>
                            <td>@template.dcis.fragments.ced(t = t, ced = member.ced(), label = t.text("ced.real-date"), date = member.date())</td>
                        </tr>
                    @endfor
                </tbody>
            </table>
        </div>
    @else
        <div class="table-responsive">
            <table class="table table-sm align-middle">
                <caption class="visually-hidden">${t.text("decision-point.tab.rows")}</caption>
                <thead><tr>
                    <th scope="col">${t.text("decision-point.column.source")}</th>
                    <th scope="col">${t.text("decision-point.column.name")}</th>
                    <th scope="col">${t.text("decision-point.column.faction")}</th>
                    <th scope="col">${t.text("decision-point.column.date")}</th>
                    <th scope="col">${t.text("decision-point.column.outcome")}</th>
                </tr></thead>
                <tbody>
                    @for(var row : view.rows())
                        <tr data-outcome="${row.key()}">
                            <td>${row.source()}</td>
                            <td><a href="${row.url()}">${row.name()}</a></td>
                            <td>${row.faction()}</td>
                            <td>@template.dcis.fragments.ced(t = t, ced = row.ced(), label = t.text("ced.real-date"), date = row.date())</td>
                            <td>${row.outcome()}</td>
                        </tr>
                    @endfor
                </tbody>
            </table>
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t, hxTarget = "#" + view.id())
</div>
