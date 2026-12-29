<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The calendar of the briefings of one month: the month navigation, a list of the days with briefings on narrow
     screens, and the grid of the weeks on wider ones. The page /briefings/calendar shows it, and so do the embedded
     lists of briefings; there the month navigation swaps the list given as HTMX target in place, and its links have
     ids derived from the target, so htmx keeps the focus on the used link (A11Y-18). --%>
@param de.paladinsinn.torg.dcis.web.model.CalendarView view
@param String hxTarget = null

!{var t = view.frame().t();}
!{var prefix = hxTarget != null && hxTarget.startsWith("#") ? hxTarget.substring(1) + "-month" : null;}
<nav class="d-flex flex-wrap align-items-center gap-2 gap-md-3 mb-3" aria-label="${t.text("calendar.navigation")}">
    <a class="btn btn-outline-secondary btn-sm text-nowrap" id="${prefix != null ? prefix + "-previous" : null}" href="${view.previousUrl()}"
       hx-get="${hxTarget != null ? view.previousUrl() : null}" hx-target="${hxTarget}" hx-swap="${hxTarget != null ? "outerHTML" : null}"><i class="bi bi-chevron-left" aria-hidden="true"></i> ${t.text("list.previous")}</a>
    <strong data-announce="${view.month()}">${view.month()}</strong>
    <a class="btn btn-outline-secondary btn-sm text-nowrap" id="${prefix != null ? prefix + "-next" : null}" href="${view.nextUrl()}"
       hx-get="${hxTarget != null ? view.nextUrl() : null}" hx-target="${hxTarget}" hx-swap="${hxTarget != null ? "outerHTML" : null}">${t.text("list.next")} <i class="bi bi-chevron-right" aria-hidden="true"></i></a>
    <a class="btn btn-outline-secondary btn-sm text-nowrap" id="${prefix != null ? prefix + "-today" : null}" href="${view.todayUrl()}"
       hx-get="${hxTarget != null ? view.todayUrl() : null}" hx-target="${hxTarget}" hx-swap="${hxTarget != null ? "outerHTML" : null}"><i class="bi bi-calendar-event me-1" aria-hidden="true"></i>${t.text("calendar.today")}</a>
</nav>
<%-- Narrow screens list the days with entries instead of the grid, which would need sideways scrolling. --%>
<ul class="list-group d-md-none mb-3 dcis-calendar-list">
    @for(var week : view.weeks())
        @for(int index = 0; index < week.days().size(); index++)
            !{var day = week.days().get(index);}
            @if(!day.other() && !day.entries().isEmpty())
                <li class="list-group-item ${day.today() ? "dcis-calendar-today" : ""}">
                    <div class="fw-semibold">${view.weekdays().get(index)} ${day.number()}@if(day.today()) <span class="visually-hidden">${t.text("calendar.today")}</span>@endif</div>
                    @for(var entry : day.entries())
                        <div class="small"><a href="${entry.url()}">${entry.label()}</a></div>
                    @endfor
                </li>
            @endif
        @endfor
    @endfor
</ul>
<div class="table-responsive d-none d-md-block">
    <table class="table table-bordered dcis-calendar">
        <caption class="visually-hidden">${view.month()}</caption>
        <thead>
        <tr>
            @for(var weekday : view.weekdays())
                <th scope="col">${weekday}</th>
            @endfor
        </tr>
        </thead>
        <tbody>
        @for(var week : view.weeks())
            <tr>
                @for(var day : week.days())
                    <td class="${day.other() ? "dcis-calendar-other" : ""} ${day.today() ? "dcis-calendar-today" : ""}">
                        <div class="small fw-semibold">${day.number()}@if(day.today()) <span class="visually-hidden">${t.text("calendar.today")}</span>@endif</div>
                        @for(var entry : day.entries())
                            <div class="small"><a href="${entry.url()}">${entry.label()}</a></div>
                        @endfor
                    </td>
                @endfor
            </tr>
        @endfor
        </tbody>
    </table>
</div>
