<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The personal rating of the shown operative on a tile of its personnel file: the success level (if the tile does not
     show it already), the text of the debrief about the operative, and the button Request arbitration about the debrief
     of the briefing or the report (ADR-060). The application layer fills only what the reader may see; the button sits
     above the stretched link of the tile (position-relative), so it opens the start form and not the tile. --%>
@param de.paladinsinn.torg.dcis.web.model.ActivityView tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param boolean withSuccess = false

@if(withSuccess && tile.successLabel() != null)
    <div class="small mt-1 dcis-activity-success"><i class="bi bi-trophy me-1" aria-hidden="true"></i>${t.text("activity.success", tile.successLabel())}</div>
@endif
@if(tile.successText() != null)
    <div class="small mt-1 dcis-activity-rating dcis-text">${tile.successText()}</div>
@endif
@if(tile.arbitrationUrl() != null)
    <a class="btn btn-sm btn-outline-warning mt-2 position-relative" href="${tile.arbitrationUrl()}" data-dcis-arbitration-start="${"report".equals(tile.type()) ? "report" : "debrief"}"><i class="bi bi-bank me-1" aria-hidden="true"></i>${t.text("report".equals(tile.type()) ? "arbitration.action.start.report" : "arbitration.action.start.debrief")}</a>
@endif
