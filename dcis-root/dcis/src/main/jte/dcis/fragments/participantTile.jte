<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A participant of a briefing or a report with portrait, like the operative tile, plus the participation status.
     The status is shown as text, the colour only supports it. --%>
@param de.paladinsinn.torg.dcis.web.model.ParticipantView tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

<a class="dcis-tile dcis-participant-tile card text-decoration-none" href="${tile.url()}">
    <div class="dcis-portrait dcis-portrait-thumb">
        @if(tile.portraitSrc() != null)
            <img src="${tile.portraitSrc()}" alt="${t.text("portrait.alt", tile.name())}"
                 referrerpolicy="no-referrer" loading="lazy">
        @else
            <i class="bi bi-person-badge" aria-hidden="true"></i>
        @endif
    </div>
    <div class="card-body">
        <h3 class="h6 card-title mb-1">${tile.name()}
            @if(tile.retired())<span class="badge text-bg-secondary ms-1">${t.label("status", "retired")}</span>@endif
        </h3>
        <div class="small mb-1"><span class="${tile.statusCss()}"><span class="visually-hidden">${t.text("participation.label")}: </span>${tile.statusLabel()}</span></div>
        <div class="small">${tile.clearance()}</div>
        <div class="small">@template.dcis.fragments.cosmBadge(cosm = tile.cosm())</div>
        @if(tile.occupation() != null)
            <div class="small text-muted">${tile.occupation()}</div>
        @endif
        @if(tile.crossFaction())
            <div class="small text-warning-emphasis"><i class="bi bi-exclamation-triangle me-1" aria-hidden="true"></i>${t.text("participation.cross-faction", tile.factionLabel())}</div>
        @endif
    </div>
</a>
