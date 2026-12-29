<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The calendar of the articles of one month (ADR-065): the month navigation, a list of the days with articles on narrow
     screens, and the grid of the weeks on wider ones; the style sheet shows one of them. Only the grid shows days without
     articles. A headline carries its language (WCAG 3.1.2).

     All days are Core Earth Dates (CED); the marked day is the current one of the campaign.

     t         the texts.
     calendar  the month. --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param de.paladinsinn.torg.cen.web.CalendarView calendar

<h2 class="cen-section-title">${calendar.month()}</h2>
<nav aria-label="${t.text("calendar.navigation")}">
    <ul class="cen-view-list cen-month-list">
        @if(calendar.previousUrl() != null)
            <li><a class="cen-view-link" href="${calendar.previousUrl()}" rel="prev"><i class="bi bi-chevron-left" aria-hidden="true"></i> ${t.text("calendar.previous")}</a></li>
        @endif
        <li><a class="cen-view-link" href="${calendar.todayUrl()}">${t.text("calendar.current")}</a></li>
        @if(calendar.nextUrl() != null)
            <li><a class="cen-view-link" href="${calendar.nextUrl()}" rel="next">${t.text("calendar.next")} <i class="bi bi-chevron-right" aria-hidden="true"></i></a></li>
        @endif
    </ul>
</nav>
<p class="cen-calendar-hint">${t.text("calendar.hint")}</p>
@if(calendar.empty())
    <p class="cen-empty">${t.text("calendar.empty")}</p>
@endif
<ul class="cen-calendar-days">
    @for(var week : calendar.weeks())
        @for(int index = 0; index < week.days().size(); index++)
            !{var day = week.days().get(index);}
            @if(!day.entries().isEmpty())
                <li class="${day.today() ? "cen-calendar-today" : null}">
                    <span class="cen-calendar-number">${calendar.weekdays().get(index)} ${day.number()}@if(day.today()) (${t.text("calendar.today")})@endif</span>
                    <ul>
                        @for(var entry : day.entries())
                            <li><a href="${entry.href()}" lang="${entry.language()}">${entry.title()}</a></li>
                        @endfor
                    </ul>
                </li>
            @endif
        @endfor
    @endfor
</ul>
<table class="cen-calendar">
    <caption class="visually-hidden">${calendar.month()}</caption>
    <thead>
        <tr>
            @for(var weekday : calendar.weekdays())
                <th scope="col">${weekday}</th>
            @endfor
        </tr>
    </thead>
    <tbody>
        @for(var week : calendar.weeks())
            <tr>
                @for(var day : week.days())
                    <td class="${day.other() ? "cen-calendar-other" : day.today() ? "cen-calendar-today" : null}">
                        <span class="cen-calendar-number">${day.number()}@if(day.today()) <span class="visually-hidden">${t.text("calendar.today")}</span>@endif</span>
                        @if(!day.entries().isEmpty())
                            <ul>
                                @for(var entry : day.entries())
                                    <li><a href="${entry.href()}" lang="${entry.language()}">${entry.title()}</a></li>
                                @endfor
                            </ul>
                        @endif
                    </td>
                @endfor
            </tr>
        @endfor
    </tbody>
</table>
