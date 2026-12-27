<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The switch between the list and the calendar of briefings, in the title bar of a page (inside
     div.dcis-page-actions) or right-aligned above an embedded list. The shown view is marked as active and as the
     current page. With an HTMX target, the links swap the embedded list in place; without JavaScript they are plain
     links. The links then have ids derived from the target, so htmx keeps the focus on the used link (A11Y-18). --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param boolean calendar
@param String listUrl
@param String calendarUrl
@param String hxTarget = null

!{var prefix = hxTarget != null && hxTarget.startsWith("#") ? hxTarget.substring(1) + "-view" : null;}

<div class="btn-group btn-group-sm dcis-view-toggle" role="group" aria-label="${t.text("view.label")}">
    <a class="btn btn-outline-secondary ${calendar ? "" : "active"}" id="${prefix != null ? prefix + "-list" : null}" href="${listUrl}"
       aria-current="${calendar ? "false" : "page"}"
       hx-get="${hxTarget != null ? listUrl : null}" hx-target="${hxTarget}" hx-swap="${hxTarget != null ? "outerHTML" : null}"><i class="bi bi-list me-1" aria-hidden="true"></i>${t.text("view.list")}</a>
    <a class="btn btn-outline-secondary ${calendar ? "active" : ""}" id="${prefix != null ? prefix + "-calendar" : null}" href="${calendarUrl}"
       aria-current="${calendar ? "page" : "false"}"
       hx-get="${hxTarget != null ? calendarUrl : null}" hx-target="${hxTarget}" hx-swap="${hxTarget != null ? "outerHTML" : null}"><i class="bi bi-calendar3 me-1" aria-hidden="true"></i>${t.text("view.calendar")}</a>
</div>
