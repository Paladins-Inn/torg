<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The form of a new or a changed API key (ADR-061): the owner enters the description, the roles, and the expiry
     (the last day, within the maximum lifetime of the roles); an admin enters the rate limit. --%>
@param de.paladinsinn.torg.dcis.web.model.ApiKeyFormView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
!{var heading = view.isNew() ? t.text("apiKeys.form.heading") : t.text("apiKeys.form.edit.heading", view.prefix());}
@template.dcis.layout.page(frame = view.frame(), title = heading, content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-key me-2" aria-hidden="true"></i>${heading}</h1>
    </div>

    @if(!view.errors().isEmpty())
        <div class="alert alert-danger" role="alert" id="ak-errors">
            <strong>${view.isNew() ? t.text("apiKeys.form.errors") : t.text("apiKeys.form.edit.errors")}</strong>
            <ul class="mb-0">
                @for(var error : view.errors())
                    <li>${error}</li>
                @endfor
            </ul>
        </div>
    @endif

    <form method="post" action="${view.action()}" novalidate>
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        @if(view.editsDetails())
            <div class="mb-3">
                <label class="form-label" for="ak-description">${t.text("apiKeys.description")}</label>
                <input class="form-control${view.descriptionInvalid() ? " is-invalid" : ""}" id="ak-description" name="description" type="text"
                       value="${view.description()}" maxlength="200" required aria-describedby="ak-description-help"
                       aria-invalid="${view.descriptionInvalid() ? "true" : "false"}">
                <div class="form-text" id="ak-description-help">${t.text("apiKeys.description.hint")}</div>
            </div>
            <fieldset class="mb-3" aria-describedby="ak-roles-help">
                <legend class="form-label fs-6">${t.text("apiKeys.roles")}</legend>
                @if(view.roles().isEmpty())
                    <p class="text-muted mb-1">${t.text("apiKeys.roles.none")}</p>
                @endif
                @for(var role : view.roles())
                    <div class="form-check">
                        <input class="form-check-input${view.rolesInvalid() ? " is-invalid" : ""}" type="checkbox" name="roles"
                               id="ak-role-${role.value()}" value="${role.value()}" checked="${role.checked()}">
                        <label class="form-check-label" for="ak-role-${role.value()}">${role.label()}
                            @if(role.privileged())
                                <span class="badge text-bg-warning ms-1">${t.text("apiKeys.roles.privileged")}</span>
                            @endif
                        </label>
                    </div>
                @endfor
                <div class="form-text" id="ak-roles-help">${t.text("apiKeys.roles.hint")}</div>
            </fieldset>
            <div class="mb-3">
                <label class="form-label" for="ak-expires">${t.text("apiKeys.expires")}</label>
                <input class="form-control${view.expiresInvalid() ? " is-invalid" : ""}" id="ak-expires" name="expires" type="date"
                       value="${view.expires()}" min="${view.minDate()}" max="${view.maxDate()}" required aria-describedby="ak-expires-help"
                       aria-invalid="${view.expiresInvalid() ? "true" : "false"}">
                <div class="form-text" id="ak-expires-help">${view.expiresHint()}</div>
            </div>
        @else
            <dl class="row dcis-facts">
                <dt class="col-sm-3">${t.text("apiKeys.description")}</dt><dd class="col-sm-9">${view.description()}</dd>
                <dt class="col-sm-3">${t.text("apiKeys.roles")}</dt><dd class="col-sm-9">${view.keyRoles()}</dd>
                <dt class="col-sm-3">${t.text("apiKeys.expires")}</dt><dd class="col-sm-9">${view.expires()}</dd>
            </dl>
        @endif
        @if(view.limitsRate())
            <div class="mb-3">
                <label class="form-label" for="ak-rate-limit">${t.text("apiKeys.rateLimit")}</label>
                <input class="form-control${view.rateLimitInvalid() ? " is-invalid" : ""}" id="ak-rate-limit" name="rateLimit" type="number"
                       value="${view.rateLimit()}" min="-1" max="${view.maxRateLimit()}" step="1" required aria-describedby="ak-rate-limit-help"
                       aria-invalid="${view.rateLimitInvalid() ? "true" : "false"}">
                <div class="form-text" id="ak-rate-limit-help">${t.text("apiKeys.rateLimit.hint", view.maxRateLimit())}</div>
            </div>
        @endif
        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${view.isNew() ? t.text("apiKeys.form.submit") : t.text("apiKeys.form.edit.submit")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}">${t.text("action.cancel")}</a>
        </div>
    </form>
`)
