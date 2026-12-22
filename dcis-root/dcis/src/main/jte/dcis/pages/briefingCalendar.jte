<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.CalendarView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("calendar.title"), content = @`
    <div class="d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-calendar3 me-2" aria-hidden="true"></i>${t.text("calendar.heading")}</h1>
        <a class="btn btn-outline-secondary btn-sm" href="${view.frame().url("/briefings")}"><i class="bi bi-list me-1" aria-hidden="true"></i>${t.text("nav.briefings.list")}</a>
    </div>
    <nav class="d-flex flex-wrap align-items-center gap-2 gap-md-3 mb-3" aria-label="${t.text("calendar.navigation")}">
        <a class="btn btn-outline-secondary btn-sm text-nowrap" href="${view.previousUrl()}"><i class="bi bi-chevron-left" aria-hidden="true"></i> ${t.text("list.previous")}</a>
        <strong aria-live="polite">${view.month()}</strong>
        <a class="btn btn-outline-secondary btn-sm text-nowrap" href="${view.nextUrl()}">${t.text("list.next")} <i class="bi bi-chevron-right" aria-hidden="true"></i></a>
        <a class="btn btn-outline-secondary btn-sm text-nowrap" href="${view.todayUrl()}">${t.text("calendar.today")}</a>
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
                            @if(!day.other())
                                @for(var entry : day.entries())
                                    <div class="small"><a href="${entry.url()}">${entry.label()}</a></div>
                                @endfor
                            @endif
                        </td>
                    @endfor
                </tr>
            @endfor
            </tbody>
        </table>
    </div>
`)
