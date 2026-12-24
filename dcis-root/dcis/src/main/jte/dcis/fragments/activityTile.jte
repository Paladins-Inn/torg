<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A briefing or a report of an operative or a commander: the report tile for a report, the briefing tile for a
     briefing, so both look the same as in their own lists. locked: see briefingTile. --%>
@param de.paladinsinn.torg.dcis.web.model.ActivityView tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param boolean locked = false

@if("report".equals(tile.type()))
    @template.dcis.fragments.reportTile(tile = tile, t = t, locked = locked)
@else
    @template.dcis.fragments.briefingTile(tile = de.paladinsinn.torg.dcis.web.model.BriefingTileView.of(tile), t = t, activity = tile, locked = locked)
@endif
