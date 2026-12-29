<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The list of the user profiles (ADR-064): the full list of an admin with the filter of locked and closed profiles,
     or the lean list (name, user name, roles) of the roles of the profile list of the role policy. The filter works
     without JavaScript; HTMX replaces only the results. With torg.security.web.view-switch.enabled, the title bar
     offers the switch between table and tiles. There is no create button: the login creates the profiles.

     view   the list.
     t      the texts. --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.ListView view
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t

@if(view.viewSwitch())
    <div class="torg-up-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-people me-2" aria-hidden="true"></i>${t.text("user-profile.list.title")}</h1>
        <div class="torg-up-page-actions ms-auto d-flex flex-wrap gap-2">
            <div class="btn-group btn-group-sm" role="group" aria-label="${t.text("user-profile.view.label")}">
                <a class="btn btn-outline-secondary${view.tiles() ? "" : " active"}" href="${view.listUrl()}"
                   aria-current="${view.tiles() ? "false" : "page"}"><i class="bi bi-list me-1" aria-hidden="true"></i>${t.text("user-profile.view.list")}</a>
                <a class="btn btn-outline-secondary${view.tiles() ? " active" : ""}" href="${view.tilesUrl()}"
                   aria-current="${view.tiles() ? "page" : "false"}"><i class="bi bi-grid me-1" aria-hidden="true"></i>${t.text("user-profile.view.tiles")}</a>
            </div>
        </div>
    </div>
@else
    <h1 class="h4 mb-4"><i class="bi bi-people me-2" aria-hidden="true"></i>${t.text("user-profile.list.title")}</h1>
@endif

<form method="get" action="${view.action()}" id="torg-up-filter" class="row g-2 align-items-end mb-4" role="search"
      hx-get="${view.action()}" hx-target="#torg-up-results" hx-swap="outerHTML" hx-push-url="true">
    @if(view.tiles())
        <input type="hidden" name="view" value="tiles">
    @endif
    <div class="col-sm-4">
        <label class="form-label" for="torg-up-text">${t.text(view.idSearch() ? "user-profile.filter.text-or-id" : "user-profile.filter.text")}</label>
        <input class="form-control" id="torg-up-text" name="text" type="search" value="${view.text()}">
    </div>
    <div class="col-sm-3">
        <label class="form-label" for="torg-up-role">${t.text("user-profile.filter.role")}</label>
        <select class="form-select" id="torg-up-role" name="role">
            @for(var option : view.roles())
                <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
            @endfor
        </select>
    </div>
    @if(view.key() != null)
        <div class="col-sm-3">
            <label class="form-label" for="torg-up-key">${view.key().label()}</label>
            <select class="form-select" id="torg-up-key" name="${view.key().parameter()}">
                @for(var option : view.key().options())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
        </div>
        <div class="col-sm-3">
            <label class="form-label" for="torg-up-sort">${t.text("user-profile.sort.label")}</label>
            <select class="form-select" id="torg-up-sort" name="sort">
                <option value="" selected="${!view.key().sorted()}">${t.text("user-profile.field.name")}</option>
                <option value="${view.key().parameter()}" selected="${view.key().sorted()}">${view.key().label()}</option>
            </select>
        </div>
    @endif
    @if(view.mayFilterState())
        <div class="col-sm-3">
            <div class="form-check">
                <input class="form-check-input" type="checkbox" id="torg-up-locked" name="includeLocked" value="true"
                       checked="${view.includeLocked()}">
                <label class="form-check-label" for="torg-up-locked">${t.text("user-profile.filter.locked")}</label>
            </div>
            <div class="form-check">
                <input class="form-check-input" type="checkbox" id="torg-up-closed" name="includeClosed" value="true"
                       checked="${view.includeClosed()}">
                <label class="form-check-label" for="torg-up-closed">${t.text("user-profile.filter.closed")}</label>
            </div>
        </div>
    @endif
    <div class="col-sm-auto">
        <button type="submit" class="btn btn-outline-primary"><i class="bi bi-funnel me-1" aria-hidden="true"></i>${t.text("user-profile.filter.apply")}</button>
    </div>
</form>

@template.torg.user-profile.results(view = view, t = t)
