<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The tile of the related object beside a form or the facts of a detail page: the mission of a briefing or the note
     that a report answers. The form reloads it with HTMX when its select changes, so the tile always matches the
     choice. Nothing is rendered without a related object. --%>
@param de.paladinsinn.torg.dcis.web.model.RelatedTileView related = null

@if(related != null && related.mission() != null)
    <h2 class="h6">${related.t().text("related.mission")}</h2>
    @template.dcis.fragments.missionTile(tile = related.mission(), t = related.t())
@elseif(related != null && related.note() != null)
    <h2 class="h6">${related.t().text("reports.note.heading")}</h2>
    @template.dcis.fragments.noteTile(tile = related.note(), t = related.t())
@endif
