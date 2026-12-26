<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The content of the Commander factions tab of a user profile (ADR-056, ADR-064): the factions for which the
     commander runs missions and notes to operatives, and the link to the form for the owner and the admins. --%>
@param de.paladinsinn.torg.dcis.web.model.ProfileCommanderFactionsView view

!{var t = view.t();}
<section id="dcis-profile-commander-factions" aria-labelledby="dcis-commander-factions-heading">
    <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
        <h2 class="h5 mb-0" id="dcis-commander-factions-heading"><i class="bi bi-flag me-2" aria-hidden="true"></i>${t.text("userProfiles.commanderFactions.heading")}</h2>
        @if(view.editUrl() != null)
            <a class="btn btn-sm btn-primary ms-auto" href="${view.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("userProfiles.commanderFactions.edit")}</a>
        @endif
    </div>
    @if(!view.commander())
        <p class="text-muted">${t.text("userProfiles.commanderFactions.no-commander")}</p>
    @elseif(view.factions().choices().isEmpty())
        <p class="text-muted">${t.text("userProfiles.commanderFactions.none")}</p>
    @else
        <ul class="list-unstyled">
            @for(var choice : view.factions().choices())
                <li>${choice.name()} <span class="${choice.cosm().cssClass()}">${choice.cosm().label()}</span></li>
            @endfor
        </ul>
    @endif
</section>
