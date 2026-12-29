<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The detail page of a user profile (ADR-064): the details with the role form (with the resignation of the owner) and
     the lifecycle actions of the admin, the managers, and the restore roles, the
     connections (Discord link and DriveThruRPG key), and the tabs that HTMX loads on demand (API keys, history, and
     the tabs of the profile extensions of the application). The view carries only what the viewer may see.

     view   the profile.
     t      the texts.
     fieldErrors  the errors of a refused form at their fields (A11Y-16). --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.DetailView view
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t
@param de.paladinsinn.torg.core.security.web.UserProfileFieldErrors fieldErrors = de.paladinsinn.torg.core.security.web.UserProfileFieldErrors.none()

!{var csrf = view.csrf();}
<div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
    <h1 class="h4 mb-0"><i class="bi bi-person-vcard me-2" aria-hidden="true"></i>${view.name()}</h1>
    <span class="text-body-secondary">${t.text("user-profile.field.id")} <code>${view.id()}</code></span>
    @if(view.listUrl() != null)
        <a class="ms-auto btn btn-sm btn-outline-secondary" href="${view.listUrl()}"><i class="bi bi-people me-1" aria-hidden="true"></i>${t.text("user-profile.action.list")}</a>
    @endif
</div>

@template.torg.user-profile.errors(errors = view.errors(), t = t, links = fieldErrors.links())

<ul class="nav nav-tabs mb-4" role="tablist">
    @for(var tab : view.tabs())
        <li class="nav-item" role="presentation">
            <button class="nav-link${tab.active() ? " active" : ""}" id="torg-up-tab-${tab.id()}" data-bs-toggle="tab"
                    data-bs-target="#torg-up-pane-${tab.id()}" type="button" role="tab" aria-controls="torg-up-pane-${tab.id()}"
                    aria-selected="${tab.active() ? "true" : "false"}"
                    hx-get="${tab.url()}" hx-trigger="${tab.url() == null ? null : (tab.active() ? "load" : "shown.bs.tab once")}"
                    hx-target="${tab.url() == null ? null : "#torg-up-slot-" + tab.id()}" hx-swap="${tab.url() == null ? null : "innerHTML"}">${tab.label()}</button>
        </li>
    @endfor
</ul>

<div class="tab-content">
    @for(var tab : view.tabs())
        <div class="tab-pane fade${tab.active() ? " show active" : ""}" id="torg-up-pane-${tab.id()}" role="tabpanel"
             aria-labelledby="torg-up-tab-${tab.id()}" tabindex="0">
            @if(tab.id().equals("details"))
                <dl class="row">
                    <dt class="col-sm-3">${t.text("user-profile.field.roles")}</dt>
                    <dd class="col-sm-9">
                        @if(view.roles().isEmpty())
                            <span class="text-body-secondary">${t.text("user-profile.value.none")}</span>
                        @endif
                        @for(var role : view.roles())
                            <span class="badge text-bg-secondary me-1">${role}</span>
                        @endfor
                    </dd>
                    @for(var fact : view.facts())
                        <dt class="col-sm-3">${fact.label()}</dt>
                        <dd class="col-sm-9">
                            @if(fact.value() == null)
                                <span class="text-body-secondary">${t.text("user-profile.value.none")}</span>
                            @elseif(fact.code())
                                <code>${fact.value()}</code>
                            @else
                                ${fact.value()}
                            @endif
                        </dd>
                    @endfor
                </dl>

                @if(view.editUrl() != null || view.admin() != null || view.closeOwn() != null)
                    <div class="d-flex flex-wrap gap-2 mb-4">
                        @if(view.editUrl() != null)
                            <a class="btn btn-primary" href="${view.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("user-profile.action.edit")}</a>
                        @endif
                        @if(view.closeOwn() != null)
                            <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#torg-up-close-own-modal">
                                <i class="bi bi-person-x me-1" aria-hidden="true"></i>${t.text("user-profile.action.closeOwn")}</button>
                        @endif
                        @if(view.admin() != null)
                            @if(view.admin().lockAction() != null)
                                <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#torg-up-lock-modal">
                                    <i class="bi bi-lock me-1" aria-hidden="true"></i>${t.text("user-profile.action.lock")}</button>
                            @endif
                            @if(view.admin().unlockAction() != null)
                                <form method="post" action="${view.admin().unlockAction()}">
                                    @if(csrf != null)
                                        <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                    @endif
                                    <button type="submit" class="btn btn-outline-primary"><i class="bi bi-unlock me-1" aria-hidden="true"></i>${t.text("user-profile.action.unlock")}</button>
                                </form>
                            @endif
                            @if(view.admin().closeAction() != null)
                                <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#torg-up-close-modal">
                                    <i class="bi bi-person-x me-1" aria-hidden="true"></i>${t.text("user-profile.action.close")}</button>
                            @endif
                            @if(view.admin().restoreAction() != null)
                                <form method="post" action="${view.admin().restoreAction()}">
                                    @if(csrf != null)
                                        <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                    @endif
                                    <button type="submit" class="btn btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("user-profile.action.restore")}</button>
                                </form>
                            @endif
                            @if(view.admin().holdAction() != null)
                                <form method="post" action="${view.admin().holdAction()}">
                                    @if(csrf != null)
                                        <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                    @endif
                                    <button type="submit" class="btn btn-outline-secondary"><i class="bi bi-shield-lock me-1" aria-hidden="true"></i>${t.text("user-profile.action.hold")}</button>
                                </form>
                            @endif
                            @if(view.admin().releaseAction() != null)
                                <form method="post" action="${view.admin().releaseAction()}">
                                    @if(csrf != null)
                                        <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                    @endif
                                    <button type="submit" class="btn btn-outline-secondary"><i class="bi bi-shield-x me-1" aria-hidden="true"></i>${t.text("user-profile.action.release")}</button>
                                </form>
                            @endif
                        @endif
                    </div>
                @endif

                @if(view.closeOwnHint() != null)
                    <p class="form-text mb-4" id="torg-up-close-own-hint">${view.closeOwnHint()}</p>
                @endif

                @if(view.roleForm() != null)
                    <section class="card mb-4" aria-labelledby="torg-up-roles-heading">
                        <div class="card-body">
                            <h2 class="h5 card-title" id="torg-up-roles-heading">${t.text("user-profile.roles.heading")}</h2>
                            @if(view.roleForm().changesRoles())
                                <form method="post" action="${view.roleForm().action()}" class="mb-3">
                                    @if(csrf != null)
                                        <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                    @endif
                                    @for(var role : view.roleForm().shown())
                                        <input type="hidden" name="shownRoles" value="${role}">
                                    @endfor
                                    @if(!view.roleForm().fixed().isEmpty())
                                        <fieldset class="mb-3">
                                            <legend class="form-label fs-6">${t.text("user-profile.roles.fixed")}</legend>
                                            @for(var choice : view.roleForm().fixed())
                                                <div class="form-check form-check-inline">
                                                    <input class="form-check-input" type="checkbox" id="torg-up-role-${choice.value()}" name="roles"
                                                           value="${choice.value()}" checked="${choice.selected()}">
                                                    <label class="form-check-label" for="torg-up-role-${choice.value()}">${choice.label()}</label>
                                                </div>
                                            @endfor
                                        </fieldset>
                                    @endif
                                    @for(var family : view.roleForm().families())
                                        <fieldset class="mb-3" aria-describedby="${family.fieldName() == null ? null : "torg-up-" + family.fieldName() + "-hint"}">
                                            <legend class="form-label fs-6">${family.label()}</legend>
                                            @for(var choice : family.roles())
                                                <div class="form-check">
                                                    <input class="form-check-input" type="checkbox" id="torg-up-role-${choice.value()}" name="roles"
                                                           value="${choice.value()}" checked="${choice.selected()}">
                                                    <label class="form-check-label" for="torg-up-role-${choice.value()}">${choice.label()}</label>
                                                </div>
                                            @endfor
                                            <%-- A family with a closed list of scopes shows the whole list as choices. --%>
                                            @if(family.fieldName() != null)
                                                <label class="form-label mt-2" for="torg-up-${family.fieldName()}">${t.text("user-profile.roles.add", family.label())}</label>
                                                <input class="form-control" id="torg-up-${family.fieldName()}" name="${family.fieldName()}" type="text"
                                                       maxlength="200" autocomplete="off">
                                                <div class="form-text" id="torg-up-${family.fieldName()}-hint">${t.text("user-profile.roles.add.hint")}</div>
                                            @endif
                                        </fieldset>
                                    @endfor
                                    <div class="form-text mb-2">${t.text("user-profile.roles.hint")}</div>
                                    <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("user-profile.roles.submit")}</button>
                                </form>
                            @endif
                            @if(view.roleForm().resigns())
                                <div class="mb-3">
                                    <p class="form-text mb-2">${t.text("user-profile.roles.resign.hint")}</p>
                                    <div class="d-flex flex-wrap gap-2">
                                        @for(var choice : view.roleForm().resign())
                                            <form method="post" action="${view.roleForm().resignAction()}">
                                                @if(csrf != null)
                                                    <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                                @endif
                                                <input type="hidden" name="role" value="${choice.value()}">
                                                <button type="submit" class="btn btn-outline-danger"><i class="bi bi-person-dash me-1" aria-hidden="true"></i>${t.text("user-profile.roles.resign", choice.label())}</button>
                                            </form>
                                        @endfor
                                    </div>
                                </div>
                            @endif
                            @if(view.roleForm().reloadAction() != null)
                                <form method="post" action="${view.roleForm().reloadAction()}">
                                    @if(csrf != null)
                                        <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                    @endif
                                    <button type="submit" class="btn btn-outline-secondary"><i class="bi bi-arrow-repeat me-1" aria-hidden="true"></i>${t.text("user-profile.roles.reload")}</button>
                                </form>
                            @endif
                        </div>
                    </section>
                @endif
            @elseif(tab.id().equals("connections"))
                @if(view.discord() != null)
                    <section class="card mb-4" aria-labelledby="torg-up-discord-heading">
                        <div class="card-body">
                            <h2 class="h5 card-title" id="torg-up-discord-heading"><i class="bi bi-discord me-2" aria-hidden="true"></i>${t.text("user-profile.discord.heading")}</h2>
                            <p>${view.discord().linked() ? t.text("user-profile.discord.linked", view.discord().discordId()) : t.text("user-profile.discord.unlinked")}</p>
                            @if(view.discord().code() != null)
                                <div class="alert alert-info" role="status">
                                    <p class="mb-1">${view.discord().instruction()}</p>
                                    <p class="mb-1"><code class="fs-5">${view.discord().code()}</code></p>
                                    <p class="mb-0">${t.text("user-profile.discord.expires", view.discord().codeExpires())}</p>
                                </div>
                            @endif
                            <div class="d-flex flex-wrap gap-2">
                                @if(view.discord().issueAction() != null)
                                    <form method="post" action="${view.discord().issueAction()}">
                                        @if(csrf != null)
                                            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                        @endif
                                        <button type="submit" class="btn btn-primary"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${t.text("user-profile.discord.issue")}</button>
                                    </form>
                                @endif
                                @if(view.discord().unlinkAction() != null)
                                    <form method="post" action="${view.discord().unlinkAction()}">
                                        @if(csrf != null)
                                            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                        @endif
                                        <button type="submit" class="btn btn-outline-danger"><i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("user-profile.discord.unlink")}</button>
                                    </form>
                                @endif
                            </div>
                        </div>
                    </section>
                @endif
                @if(view.driveThru() != null)
                    <section class="card mb-4" aria-labelledby="torg-up-drivethru-heading">
                        <div class="card-body">
                            <h2 class="h5 card-title" id="torg-up-drivethru-heading"><i class="bi bi-key me-2" aria-hidden="true"></i>${t.text("user-profile.drivethrurpg.heading")}</h2>
                            <p>${view.driveThru().stored() ? t.text("user-profile.drivethrurpg.stored") : t.text("user-profile.drivethrurpg.missing")}</p>
                            @if(view.driveThru().setAction() != null)
                                <form method="post" action="${view.driveThru().setAction()}" class="mb-2" autocomplete="off">
                                    @if(csrf != null)
                                        <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                    @endif
                                    <label class="form-label" for="torg-up-drivethru-key">${t.text("user-profile.drivethrurpg.key")}</label>
                                    <input class="form-control${fieldErrors.text("torg-up-drivethru-key") != null ? " is-invalid" : ""}" id="torg-up-drivethru-key" name="key" type="password" required
                                           maxlength="${view.driveThru().maxLength()}" autocomplete="off"
                                           aria-invalid="${fieldErrors.text("torg-up-drivethru-key") != null ? "true" : null}"
                                           aria-describedby="${fieldErrors.describedBy("torg-up-drivethru-key", "torg-up-drivethru-hint")}">
                                    @template.torg.user-profile.fieldError(errors = fieldErrors, id = "torg-up-drivethru-key")
                                    <div class="form-text" id="torg-up-drivethru-hint">${t.text("user-profile.drivethrurpg.hint")}</div>
                                    <button type="submit" class="btn btn-primary mt-2"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("user-profile.drivethrurpg.save")}</button>
                                </form>
                            @endif
                            @if(view.driveThru().removeAction() != null)
                                <form method="post" action="${view.driveThru().removeAction()}">
                                    @if(csrf != null)
                                        <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                    @endif
                                    <button type="submit" class="btn btn-outline-danger"><i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("user-profile.drivethrurpg.remove")}</button>
                                </form>
                            @endif
                        </div>
                    </section>
                @endif
            @else
                <div id="torg-up-slot-${tab.id()}" aria-live="polite"></div>
            @endif
        </div>
    @endfor
</div>

@if(view.admin() != null && view.admin().lockAction() != null)
    @template.torg.user-profile.confirmModal(modalId = "torg-up-lock-modal", action = view.admin().lockAction(), csrf = csrf,
        title = t.text("user-profile.confirm.lock.title"), text = t.text("user-profile.confirm.lock.text"),
        confirm = t.text("user-profile.action.lock"), icon = "bi-lock", t = t)
@endif
@if(view.closeOwn() != null)
    @template.torg.user-profile.confirmModal(modalId = "torg-up-close-own-modal", action = view.closeOwn(), csrf = csrf,
        title = t.text("user-profile.confirm.closeOwn.title"), text = t.text("user-profile.confirm.closeOwn.text"),
        confirm = t.text("user-profile.action.closeOwn"), icon = "bi-person-x", t = t)
@endif
@if(view.admin() != null && view.admin().closeAction() != null)
    @template.torg.user-profile.confirmModal(modalId = "torg-up-close-modal", action = view.admin().closeAction(), csrf = csrf,
        title = t.text("user-profile.confirm.close.title"), text = t.text("user-profile.confirm.close.text"),
        confirm = t.text("user-profile.action.close"), icon = "bi-person-x", t = t)
@endif
