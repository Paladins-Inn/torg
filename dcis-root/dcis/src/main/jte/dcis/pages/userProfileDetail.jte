<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The detail page of a user profile (ADR-056): the view model carries only the fields the viewer may see. --%>
@param de.paladinsinn.torg.dcis.web.model.UserProfileDetailView view
<%-- The API keys tab (ADR-061), from ApiKeyTabAdvice: the fragment URL for the owner, judges, and admins; else null. --%>
@param String apiKeysUrl = null
@param boolean apiKeysActive = false

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
!{var keysTab = apiKeysUrl != null && apiKeysActive;}
!{var detailsTab = view.active("details") && !keysTab;}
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
            <button class="nav-link${detailsTab ? " active" : ""}" id="dcis-tab-details" data-bs-toggle="tab" data-bs-target="#dcis-pane-details"
                    type="button" role="tab" aria-controls="dcis-pane-details" aria-selected="${detailsTab ? "true" : "false"}">${t.text("detail.tab.details")}</button>
        </li>
        @if(view.hasCommanderTabs())
        <li class="nav-item" role="presentation">
            <button class="nav-link${view.active("briefings") ? " active" : ""}" id="dcis-tab-briefings" data-bs-toggle="tab" data-bs-target="#dcis-pane-briefings"
                    type="button" role="tab" aria-controls="dcis-pane-briefings" aria-selected="${view.active("briefings") ? "true" : "false"}"
                    hx-get="${view.briefingsUrl()}" hx-trigger="${view.active("briefings") ? "load" : "click once"}"
                    hx-target="#dcis-commander-briefings-slot" hx-swap="innerHTML">${t.text("detail.tab.missions")}</button>
        </li>
        <li class="nav-item" role="presentation">
            <button class="nav-link${view.active("reports") ? " active" : ""}" id="dcis-tab-reports" data-bs-toggle="tab" data-bs-target="#dcis-pane-reports"
                    type="button" role="tab" aria-controls="dcis-pane-reports" aria-selected="${view.active("reports") ? "true" : "false"}"
                    hx-get="${view.reportsUrl()}" hx-trigger="${view.active("reports") ? "load" : "click once"}"
                    hx-target="#dcis-commander-reports-slot" hx-swap="innerHTML">${t.text("detail.tab.reports")}</button>
        </li>
        @endif
        @if(view.hasOperativesTab())
        <li class="nav-item" role="presentation">
            <button class="nav-link${view.active("operatives") ? " active" : ""}" id="dcis-tab-operatives" data-bs-toggle="tab" data-bs-target="#dcis-pane-operatives"
                    type="button" role="tab" aria-controls="dcis-pane-operatives" aria-selected="${view.active("operatives") ? "true" : "false"}"
                    hx-get="${view.operativesUrl()}" hx-trigger="${view.active("operatives") ? "load" : "click once"}"
                    hx-target="#dcis-operatives-slot" hx-swap="innerHTML">${t.text("detail.tab.operatives")}</button>
        </li>
        @endif
        @if(apiKeysUrl != null)
        <li class="nav-item" role="presentation">
            <button class="nav-link${keysTab ? " active" : ""}" id="dcis-tab-api-keys" data-bs-toggle="tab" data-bs-target="#dcis-pane-api-keys"
                    type="button" role="tab" aria-controls="dcis-pane-api-keys" aria-selected="${keysTab ? "true" : "false"}"
                    hx-get="${apiKeysUrl}" hx-trigger="${keysTab ? "load" : "click once"}"
                    hx-target="#dcis-api-keys-slot" hx-swap="innerHTML">${t.text("detail.tab.api-keys")}</button>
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
    <div class="tab-pane fade${detailsTab ? " show active" : ""}" id="dcis-pane-details" role="tabpanel" aria-labelledby="dcis-tab-details" tabindex="0">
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
                <dt class="col-sm-3">${t.text("userProfiles.email")}</dt><dd class="col-sm-9">${view.email() == null ? t.text("operative.none") : view.email()}</dd>
                <dt class="col-sm-3">${t.text("userProfiles.discordId")}</dt><dd class="col-sm-9">${view.discordId() == null ? t.text("operative.none") : view.discordId()}</dd>
            @endif
            @if(view.timeZone() != null)
                <dt class="col-sm-3">${t.text("userProfiles.timeZone")}</dt><dd class="col-sm-9">${view.timeZone()}</dd>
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

        @if(view.ownRoles() != null)
            <%-- Self-service of the own roles (ADR-056): HANDLER and COMMANDER, and the resignation of JUDGE and ORGA. --%>
            <section class="card mb-4" aria-labelledby="up-own-roles">
                <div class="card-body">
                    <h2 class="h5 card-title" id="up-own-roles">${t.text("userProfiles.ownRoles.heading")}</h2>
                    <form method="post" action="${view.ownRoles().action()}" class="mb-3">
                        @if(csrf != null)
                            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                        @endif
                        <input type="hidden" name="version" value="${view.version()}">
                        <fieldset>
                            <legend class="form-label fs-6">${t.text("userProfiles.roles")}</legend>
                            @for(var choice : view.ownRoles().roles())
                                <div class="form-check form-check-inline">
                                    <input class="form-check-input" type="checkbox" id="up-own-role-${choice.value()}" name="roles"
                                           value="${choice.value()}" checked="${choice.selected()}" aria-describedby="up-own-roles-hint">
                                    <label class="form-check-label" for="up-own-role-${choice.value()}">${choice.label()}</label>
                                </div>
                            @endfor
                            <div class="form-text" id="up-own-roles-hint">${t.text("userProfiles.ownRoles.hint")}</div>
                        </fieldset>
                        <button type="submit" class="btn btn-primary mt-2"><i class="bi bi-person-check me-1" aria-hidden="true"></i>${t.text("userProfiles.ownRoles.submit")}</button>
                    </form>
                    @for(var resignation : view.ownRoles().resignation())
                        <button type="button" class="btn btn-outline-danger me-2" data-bs-toggle="modal"
                                data-bs-target="#${resignation.modalId()}">
                            <i class="bi bi-box-arrow-right me-1" aria-hidden="true"></i>${t.text("userProfiles.resign.action", resignation.label())}
                        </button>
                    @endfor
                </div>
            </section>
            @for(var resignation : view.ownRoles().resignation())
                @template.dcis.fragments.confirmModal(modalId = resignation.modalId(), action = resignation.action(), csrf = csrf,
                    title = t.text("userProfiles.resign.title", resignation.label()), text = t.text("userProfiles.resign.text", resignation.label()),
                    confirm = t.text("userProfiles.resign.confirm"), cancel = t.text("action.cancel"), danger = true)
            @endfor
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
                                        <input class="form-check-input" type="checkbox" id="up-role-${choice.value()}" name="roles"
                                               value="${choice.value()}" checked="${choice.selected()}" aria-describedby="up-roles-hint">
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
    <%-- The tab buttons load their fragments lazily (click once); the tab named by ?tab= loads at once. --%>
    @if(view.hasCommanderTabs())
    <div class="tab-pane fade${view.active("briefings") ? " show active" : ""}" id="dcis-pane-briefings" role="tabpanel" aria-labelledby="dcis-tab-briefings" tabindex="0">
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
        <section class="mb-4" aria-labelledby="dcis-commander-briefings-heading">
            <h2 class="h5" id="dcis-commander-briefings-heading"><i class="bi bi-megaphone me-2" aria-hidden="true"></i>${t.text("userProfiles.commander.briefings")}</h2>
            <div id="dcis-commander-briefings-slot" aria-live="polite"></div>
        </section>
    </div>
    <div class="tab-pane fade${view.active("reports") ? " show active" : ""}" id="dcis-pane-reports" role="tabpanel" aria-labelledby="dcis-tab-reports" tabindex="0">
        <section class="mb-4" aria-labelledby="dcis-commander-reports-heading">
            <h2 class="h5" id="dcis-commander-reports-heading"><i class="bi bi-file-earmark-text me-2" aria-hidden="true"></i>${t.text("userProfiles.commander.reports")}</h2>
            <div id="dcis-commander-reports-slot" aria-live="polite"></div>
        </section>
    </div>
    @endif
    @if(view.hasOperativesTab())
    <div class="tab-pane fade${view.active("operatives") ? " show active" : ""}" id="dcis-pane-operatives" role="tabpanel" aria-labelledby="dcis-tab-operatives" tabindex="0">
        <div id="dcis-operatives-slot" aria-live="polite"></div>
    </div>
    @endif
    @if(apiKeysUrl != null)
    <div class="tab-pane fade${keysTab ? " show active" : ""}" id="dcis-pane-api-keys" role="tabpanel" aria-labelledby="dcis-tab-api-keys" tabindex="0">
        <div id="dcis-api-keys-slot" aria-live="polite"></div>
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
