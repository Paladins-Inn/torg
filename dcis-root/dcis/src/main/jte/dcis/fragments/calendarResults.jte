<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- An embedded list of briefings shown as calendar: the switch to the list, right-aligned, and the calendar of one
     month. The switch and the month navigation swap this element with HTMX. --%>
@param de.paladinsinn.torg.dcis.web.model.CalendarSectionView view

!{var t = view.calendar().frame().t();}
<div id="${view.id()}">
    <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
        <div class="ms-auto">
            @template.dcis.fragments.viewToggle(t = t, calendar = true, listUrl = view.listUrl(),
                calendarUrl = view.calendarUrl(), hxTarget = "#" + view.id())
        </div>
    </div>
    @template.dcis.fragments.briefingCalendar(view = view.calendar(), hxTarget = "#" + view.id())
</div>
