<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The detail page of a user profile (ADR-056): the view model carries only the fields the viewer may see. --%>
@param de.paladinsinn.torg.dcis.web.model.UserProfileDetailView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), title = view.name(), content = @`
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-person-vcard me-2" aria-hidden="true"></i>${t.text("userProfiles.detail.heading")}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("userProfiles.id")}</span> <code>${view.id()}</code></span>
    </div>

    @if(!view.errors().isEmpty())
        <div class="alert alert-danger" role="alert">
            <strong>${t.text("userProfiles.form.errors")}</strong>
            <ul class="mb-0">
                @for(var error : view.errors())
                    <li>${error}</li>
                @endfor
            </ul>
        </div>
    @endif

    <ul class="nav nav-tabs mb-4" id="dcis-detail-tabs" role="tablist">
        <li class="nav-item" role="presentation">
            <button class="nav-link${view.active("details") ? " active" : ""}" id="dcis-tab-details" data-bs-toggle="tab" data-bs-target="#dcis-pane-details"
                    type="button" role="tab" aria-controls="dcis-pane-details" aria-selected="${view.active("details") ? "true" : "false"}">${t.text("detail.tab.details")}</button>
        </li>
        @if(view.hasCommanderTab())
        <li class="nav-item" role="presentation">
            <button class="nav-link${view.active("commander") ? " active" : ""}" id="dcis-tab-commander" data-bs-toggle="tab" data-bs-target="#dcis-pane-commander"
                    type="button" role="tab" aria-controls="dcis-pane-commander" aria-selected="${view.active("commander") ? "true" : "false"}">${t.text("detail.tab.commander")}</button>
        </li>
        @endif
        @if(view.hasHandlerTab())
        <li class="nav-item" role="presentation">
            <button class="nav-link${view.active("handler") ? " active" : ""}" id="dcis-tab-handler" data-bs-toggle="tab" data-bs-target="#dcis-pane-handler"
                    type="button" role="tab" aria-controls="dcis-pane-handler" aria-selected="${view.active("handler") ? "true" : "false"}">${t.text("detail.tab.handler")}</button>
        </li>
        @endif
        <li class="nav-item" role="presentation">
            <button class="nav-link" id="dcis-tab-history" data-bs-toggle="tab" data-bs-target="#dcis-pane-history"
                    type="button" role="tab" aria-controls="dcis-pane-history" aria-selected="false"
                    hx-get="${view.historyUrl()}" hx-trigger="click once" hx-target="#dcis-history-slot"
                    hx-swap="innerHTML">${t.text("detail.tab.history")}</button>
        </li>
    </ul>

    <div class="tab-content">
    <div class="tab-pane fade${view.active("details") ? " show active" : ""}" id="dcis-pane-details" role="tabpanel" aria-labelledby="dcis-tab-details" tabindex="0">
        <dl class="row dcis-facts">
            <dt class="col-sm-3">${t.text("userProfiles.name")}</dt><dd class="col-sm-9">${view.name()}</dd>
            <dt class="col-sm-3">${t.text("userProfiles.userName")}</dt><dd class="col-sm-9"><code>${view.userName()}</code></dd>
            <dt class="col-sm-3">${t.text("userProfiles.roles")}</dt>
            <dd class="col-sm-9">
                @for(var role : view.roles())
                    <span class="badge text-bg-secondary me-1">${role}</span>
                @endfor
            </dd>
            <dt class="col-sm-3">${t.text("userProfiles.visibility")}</dt>
            <dd class="col-sm-9">${view.publiclyVisible() ? t.text("userProfiles.visibility.public") : t.text("userProfiles.visibility.private")}</dd>
            <dt class="col-sm-3">${t.text("userProfiles.created")}</dt><dd class="col-sm-9">${view.created() == null || view.created().isEmpty() ? t.text("operative.none") : view.created()}</dd>
            <dt class="col-sm-3">${t.text("userProfiles.modified")}</dt><dd class="col-sm-9">${view.modified() == null || view.modified().isEmpty() ? t.text("operative.none") : view.modified()}</dd>
            @if(view.deleted() != null)
                <dt class="col-sm-3">${t.text("userProfiles.status")}</dt>
                <dd class="col-sm-9">${t.text("userProfiles.status.deactivated-on", view.deleted())}</dd>
            @endif
            @if(view.showContact())
                <dt class="col-sm-3">${t.text("userProfiles.email")}</dt><dd class="col-sm-9">${view.email() == null ? "-" : view.email()}</dd>
                <dt class="col-sm-3">${t.text("userProfiles.discordId")}</dt><dd class="col-sm-9">${view.discordId() == null ? "-" : view.discordId()}</dd>
            @endif
            @if(view.issuer() != null)
                <dt class="col-sm-3">${t.text("userProfiles.issuer")}</dt><dd class="col-sm-9"><code>${view.issuer()}</code></dd>
                <dt class="col-sm-3">${t.text("userProfiles.subject")}</dt><dd class="col-sm-9"><code>${view.subject()}</code></dd>
            @endif
        </dl>

        @if(view.blacklist() != null)
            <section class="mb-4" aria-labelledby="up-blacklist">
                <h2 class="h5" id="up-blacklist">${t.text("userProfiles.blacklist")}</h2>
                @if(view.blacklist().isEmpty())
                    <p class="text-muted">${t.text("userProfiles.blacklist.empty")}</p>
                @else
                    <ul>
                        @for(var blocked : view.blacklist())
                            <li>${blocked}</li>
                        @endfor
                    </ul>
                @endif
            </section>
        @endif

        @if(view.canManage())
            <div class="d-flex flex-wrap gap-2 mb-4">
                @if(view.deleted() == null)
                    <a class="btn btn-primary" href="${view.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("action.edit")}</a>
                    <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#dcis-delete-modal">
                        <i class="bi bi-person-x me-1" aria-hidden="true"></i>${t.text("userProfiles.action.deactivate")}
                    </button>
                @else
                    <form method="post" action="${view.restoreUrl()}">
                        @if(csrf != null)
                            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                        @endif
                        <button type="submit" class="btn btn-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("userProfiles.action.restore")}</button>
                    </form>
                @endif
            </div>
        @endif

        @if(!view.roleChoices().isEmpty() || view.canReloadRoles())
            <section class="card mb-4" aria-labelledby="up-roles">
                <div class="card-body">
                    <h2 class="h5 card-title" id="up-roles">${t.text("userProfiles.roles.heading")}</h2>
                    @if(!view.roleChoices().isEmpty())
                        <form method="post" action="${view.rolesUrl()}" class="mb-3">
                            @if(csrf != null)
                                <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                            @endif
                            <input type="hidden" name="version" value="${view.version()}">
                            <fieldset>
                                <legend class="form-label fs-6">${t.text("userProfiles.roles")}</legend>
                                @for(var choice : view.roleChoices())
                                    <div class="form-check form-check-inline">
                                        @if("HANDLER".equals(choice.value()))
                                            <%-- The base role is never removed: the box is disabled, a hidden field sends it. --%>
                                            <input type="hidden" name="roles" value="HANDLER">
                                            <input class="form-check-input" type="checkbox" id="up-role-${choice.value()}" checked disabled
                                                   aria-describedby="up-roles-hint">
                                        @else
                                            <input class="form-check-input" type="checkbox" id="up-role-${choice.value()}" name="roles"
                                                   value="${choice.value()}" checked="${choice.selected()}">
                                        @endif
                                        <label class="form-check-label" for="up-role-${choice.value()}">${choice.label()}</label>
                                    </div>
                                @endfor
                                <div class="form-text" id="up-roles-hint">${t.text("userProfiles.roles.hint")}</div>
                            </fieldset>
                            <div class="mb-3 mt-2">
                                <label class="form-label" for="up-role-history">${t.text("form.history-entry")}</label>
                                <input class="form-control" id="up-role-history" name="historyEntry" type="text" maxlength="5000"
                                       value="${view.roleHistory()}" aria-describedby="up-role-history-hint">
                                <div class="form-text" id="up-role-history-hint">${t.text("userProfiles.roles.history-hint")}</div>
                            </div>
                            <button type="submit" class="btn btn-primary"><i class="bi bi-shield-check me-1" aria-hidden="true"></i>${t.text("userProfiles.roles.submit")}</button>
                        </form>
                    @endif
                    @if(view.canReloadRoles())
                        <form method="post" action="${view.reloadUrl()}">
                            @if(csrf != null)
                                <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                            @endif
                            <button type="submit" class="btn btn-outline-secondary"><i class="bi bi-arrow-repeat me-1" aria-hidden="true"></i>${t.text("userProfiles.roles.reload")}</button>
                        </form>
                    @endif
                </div>
            </section>
        @endif
    </div>
    @if(view.hasCommanderTab())
    <div class="tab-pane fade${view.active("commander") ? " show active" : ""}" id="dcis-pane-commander" role="tabpanel" aria-labelledby="dcis-tab-commander" tabindex="0">
        @if(view.commanderFactions() != null)
        <section class="mb-4" aria-labelledby="dcis-commander-factions-heading">
            <h2 class="h5" id="dcis-commander-factions-heading"><i class="bi bi-flag me-2" aria-hidden="true"></i>${t.text("userProfiles.commanderFactions.heading")}</h2>
            @if(view.commanderFactions().editable())
                <form method="post" action="${view.commanderFactions().url()}">
                    @if(csrf != null)
                        <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                    @endif
                    <input type="hidden" name="version" value="${view.commanderFactions().version()}">
                    <fieldset class="mb-3" aria-describedby="dcis-commander-factions-hint">
                        <legend class="visually-hidden">${t.text("userProfiles.commanderFactions.heading")}</legend>
                        @for(var choice : view.commanderFactions().choices())
                            <div class="form-check">
                                <input class="form-check-input" type="checkbox" id="dcis-commander-faction-${choice.slug()}" name="factions"
                                       value="${choice.slug()}" checked="${choice.checked()}">
                                <label class="form-check-label" for="dcis-commander-faction-${choice.slug()}">${choice.name()}
                                    <span class="${choice.cosm().cssClass()}">${choice.cosm().label()}</span></label>
                            </div>
                        @endfor
                        <div class="form-text" id="dcis-commander-factions-hint">${t.text("userProfiles.commanderFactions.hint")}</div>
                    </fieldset>
                    <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("userProfiles.commanderFactions.submit")}</button>
                </form>
            @elseif(view.commanderFactions().choices().isEmpty())
                <p class="text-muted">${t.text("userProfiles.commanderFactions.none")}</p>
            @else
                <ul class="list-unstyled">
                    @for(var choice : view.commanderFactions().choices())
                        <li>${choice.name()} <span class="${choice.cosm().cssClass()}">${choice.cosm().label()}</span></li>
                    @endfor
                </ul>
            @endif
        </section>
        @endif
        <%-- Both sections load when the tab is shown (intersect), each into its own slot. --%>
        <section class="mb-4" aria-labelledby="dcis-commander-briefings-heading">
            <h2 class="h5" id="dcis-commander-briefings-heading"><i class="bi bi-megaphone me-2" aria-hidden="true"></i>${t.text("userProfiles.commander.briefings")}</h2>
            <div id="dcis-commander-briefings-slot" aria-live="polite" hx-get="${view.briefingsUrl()}" hx-trigger="intersect once" hx-swap="innerHTML"></div>
        </section>
        <section class="mb-4" aria-labelledby="dcis-commander-reports-heading">
            <h2 class="h5" id="dcis-commander-reports-heading"><i class="bi bi-file-earmark-text me-2" aria-hidden="true"></i>${t.text("userProfiles.commander.reports")}</h2>
            <div id="dcis-commander-reports-slot" aria-live="polite" hx-get="${view.reportsUrl()}" hx-trigger="intersect once" hx-swap="innerHTML"></div>
        </section>
    </div>
    @endif
    @if(view.hasHandlerTab())
    <div class="tab-pane fade${view.active("handler") ? " show active" : ""}" id="dcis-pane-handler" role="tabpanel" aria-labelledby="dcis-tab-handler" tabindex="0">
        <div id="dcis-handler-slot" aria-live="polite" hx-get="${view.operativesUrl()}" hx-trigger="intersect once" hx-swap="innerHTML"></div>
    </div>
    @endif
    <div class="tab-pane fade" id="dcis-pane-history" role="tabpanel" aria-labelledby="dcis-tab-history" tabindex="0">
        <div id="dcis-history-slot" aria-live="polite"></div>
    </div>
    </div>

    @if(view.canManage() && view.deleted() == null)
        @template.dcis.fragments.confirmModal(modalId = "dcis-delete-modal", action = view.deleteUrl(), csrf = csrf,
            title = t.text("userProfiles.confirm.deactivate.title"), text = t.text("userProfiles.confirm.deactivate.text"),
            confirm = t.text("userProfiles.action.deactivate"), cancel = t.text("action.cancel"), danger = true)
    @endif
`)
