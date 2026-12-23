<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The list of the user profiles (ADR-056): a filter by role, deactivated profiles for judges and admins, a table or tiles. --%>
@param de.paladinsinn.torg.dcis.web.model.UserProfileListView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("userProfiles.list.heading"), content = @`
    <%-- No create button: a user profile is created at the first login (ADR-056). --%>
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-person-vcard me-2" aria-hidden="true"></i>${t.text("userProfiles.list.heading")}</h1>
        <div class="dcis-page-actions ms-auto d-flex flex-wrap gap-2">
            <div class="btn-group btn-group-sm" role="group" aria-label="${t.text("userProfiles.view.label")}">
                <a class="btn btn-outline-secondary ${view.tiles() ? "" : "active"}" href="${view.listUrl()}"
                   aria-current="${view.tiles() ? "false" : "page"}"><i class="bi bi-list me-1" aria-hidden="true"></i>${t.text("userProfiles.view.list")}</a>
                <a class="btn btn-outline-secondary ${view.tiles() ? "active" : ""}" href="${view.tilesUrl()}"
                   aria-current="${view.tiles() ? "page" : "false"}"><i class="bi bi-grid me-1" aria-hidden="true"></i>${t.text("userProfiles.view.tiles")}</a>
            </div>
        </div>
    </div>

    <form method="get" action="${view.frame().ctx()}/user-profile" class="row g-2 align-items-end mb-4"
          hx-get="${view.frame().ctx()}/user-profile" hx-target="#dcis-user-profiles" hx-swap="outerHTML" hx-push-url="true">
        @if(view.tiles())
            <input type="hidden" name="view" value="tiles">
        @endif
        <div class="col-sm-4">
            <label class="form-label" for="up-role">${t.text("userProfiles.filter.role")}</label>
            <select class="form-select" id="up-role" name="role">
                @for(var option : view.roles())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
        </div>
        @if(view.mayIncludeDeleted())
            <div class="col-sm-4">
                <div class="form-check">
                    <input class="form-check-input" type="checkbox" id="up-deleted" name="includeDeleted" value="true"
                           checked="${view.includeDeleted()}">
                    <label class="form-check-label" for="up-deleted">${t.text("userProfiles.filter.deleted")}</label>
                </div>
            </div>
        @endif
        <div class="col-sm-auto">
            <button type="submit" class="btn btn-outline-primary"><i class="bi bi-funnel me-1" aria-hidden="true"></i>${t.text("userProfiles.filter.apply")}</button>
        </div>
    </form>

    <div class="visually-hidden" aria-live="polite" id="dcis-status"></div>
    @template.dcis.fragments.userProfileResults(view = view)
`)
