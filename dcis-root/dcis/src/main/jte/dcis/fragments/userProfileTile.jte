<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A user profile as tile (ADR-056): the tiles view of the list of the profiles. The edit link sits outside of the tile
     link, so no link sits inside a link. --%>
@param de.paladinsinn.torg.dcis.web.model.UserProfileRow tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

<div class="dcis-tile dcis-user-profile-tile card position-relative">
    <div class="card-body">
        <div class="mb-1">
            <span class="badge text-bg-dark"><i class="bi bi-person-vcard me-1" aria-hidden="true"></i>${t.text("userProfiles.badge")}</span>
            @if(tile.deleted())<span class="badge text-bg-secondary ms-1">${t.text("userProfiles.status.deactivated")}</span>@endif
        </div>
        <h3 class="h6 card-title mb-1"><a class="stretched-link text-decoration-none" href="${tile.url()}">${tile.name()}</a></h3>
        <div class="small">
            @for(var role : tile.roles())
                <span class="badge text-bg-secondary me-1">${role}</span>
            @endfor
        </div>
        @if(tile.canManage())
            <div class="small mt-2 position-relative dcis-over-link">
                <a class="btn btn-sm btn-outline-primary" href="${tile.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("action.edit")}</a>
            </div>
        @endif
    </div>
</div>
