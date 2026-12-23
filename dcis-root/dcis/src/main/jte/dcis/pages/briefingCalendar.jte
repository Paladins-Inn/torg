<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.CalendarView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("calendar.title"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-calendar3 me-2" aria-hidden="true"></i>${t.text("calendar.heading")}</h1>
        <div class="dcis-page-actions ms-auto d-flex flex-wrap gap-2">
            @template.dcis.fragments.viewToggle(t = t, calendar = true, listUrl = view.frame().url("/briefings"),
                calendarUrl = view.frame().url("/briefings/calendar"))
        </div>
    </div>
    @template.dcis.fragments.briefingCalendar(view = view)
`)
