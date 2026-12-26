<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The content of the Blacklist tab of a user profile (ADR-056, ADR-064): the blocked profiles and the link to the form.
     A blocked profile that the viewer may not see shows as hidden. --%>
@param de.paladinsinn.torg.dcis.web.model.ProfileBlacklistView view

!{var t = view.t();}
<section id="dcis-profile-blacklist" aria-labelledby="dcis-profile-blacklist-heading">
    <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
        <h2 class="h5 mb-0" id="dcis-profile-blacklist-heading"><i class="bi bi-slash-circle me-2" aria-hidden="true"></i>${t.text("userProfiles.blacklist")}</h2>
        <a class="btn btn-sm btn-primary ms-auto" href="${view.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("userProfiles.blacklist.edit")}</a>
    </div>
    <p class="form-text">${t.text("userProfiles.blacklist.about")}</p>
    @if(view.blocked().isEmpty())
        <p class="text-muted">${t.text("userProfiles.blacklist.empty")}</p>
    @else
        <ul>
            @for(var blocked : view.blocked())
                <li>${blocked}</li>
            @endfor
        </ul>
    @endif
</section>
