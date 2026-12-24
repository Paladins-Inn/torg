<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A faction as tile (ADR-043): the list of the factions, with the badge of its cosm and its XP balance (ADR-062). The
     slug is not shown. --%>
@param de.paladinsinn.torg.dcis.web.model.FactionRow tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

<div class="dcis-tile dcis-faction-tile card position-relative">
    <div class="card-body">
        <div class="mb-1">
            <span class="badge text-bg-dark"><i class="bi bi-flag me-1" aria-hidden="true"></i>${t.text("factions.badge")}</span>
        </div>
        <h3 class="h6 card-title mb-1"><a class="stretched-link text-decoration-none" href="${tile.url()}">${tile.name()}</a></h3>
        <div class="small">@template.dcis.fragments.cosmBadge(cosm = tile.cosm())</div>
        @if(tile.xp() != null)
            <%-- The XP balance of the faction (ADR-062). --%>
            <div class="small dcis-faction-xp"><i class="bi bi-trophy me-1" aria-hidden="true"></i>${t.text("factions.xp")}: <span data-xp>${tile.xp()}</span></div>
        @endif
    </div>
</div>
