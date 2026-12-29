<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The form of a new or a changed API key (ADR-061, ADR-064): the owner enters the description, the roles, and the
     expiry within the maximum lifetime; an admin enters the rate limit.

     view   the form.
     t      the texts.
     fieldErrors  the errors of a refused form at their fields (A11Y-16). --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyFormView view
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t
@param de.paladinsinn.torg.core.security.web.UserProfileFieldErrors fieldErrors = de.paladinsinn.torg.core.security.web.UserProfileFieldErrors.none()

<h1 class="h4 mb-4"><i class="bi bi-key me-2" aria-hidden="true"></i>${view.isNew() ? t.text("user-profile.api-key.form.title") : t.text("user-profile.api-key.form.edit-title", view.prefix())}</h1>

@template.torg.user-profile.errors(errors = view.errors(), t = t, links = fieldErrors.links())

<form method="post" action="${view.action()}" novalidate>
    @if(view.csrf() != null)
        <input type="hidden" name="${view.csrf().parameterName()}" value="${view.csrf().token()}">
    @endif
    @if(view.editsDetails())
        <div class="mb-3">
            <label class="form-label" for="torg-up-ak-description">${t.text("user-profile.field.description")}</label>
            <input class="form-control${view.descriptionInvalid() ? " is-invalid" : ""}" id="torg-up-ak-description" name="description" type="text"
                   value="${view.description()}" maxlength="200" required aria-describedby="${fieldErrors.describedBy("torg-up-ak-description", "torg-up-ak-description-hint")}"
                   aria-invalid="${view.descriptionInvalid() ? "true" : "false"}">
            @template.torg.user-profile.fieldError(errors = fieldErrors, id = "torg-up-ak-description")
            <div class="form-text" id="torg-up-ak-description-hint">${t.text("user-profile.api-key.description.hint")}</div>
        </div>
        <fieldset class="mb-3" id="torg-up-ak-roles" tabindex="-1"
                  aria-describedby="${fieldErrors.describedBy("torg-up-ak-roles", "torg-up-ak-roles-hint")}">
            <legend class="form-label fs-6">${t.text("user-profile.field.roles")}</legend>
            @if(view.roles().isEmpty())
                <p class="text-body-secondary mb-1">${t.text("user-profile.api-key.roles.none")}</p>
            @endif
            @for(var role : view.roles())
                <div class="form-check">
                    <input class="form-check-input${view.rolesInvalid() ? " is-invalid" : ""}" type="checkbox" name="roles"
                           id="torg-up-ak-role-${role.value()}" value="${role.value()}" checked="${role.checked()}"
                           aria-invalid="${view.rolesInvalid() ? "true" : null}" aria-describedby="${fieldErrors.describedBy("torg-up-ak-roles", null)}">
                    <label class="form-check-label" for="torg-up-ak-role-${role.value()}">${role.label()}
                        @if(role.privileged())
                            <span class="badge text-bg-warning ms-1">${t.text("user-profile.api-key.privileged")}</span>
                        @endif
                    </label>
                </div>
            @endfor
            @template.torg.user-profile.fieldError(errors = fieldErrors, id = "torg-up-ak-roles")
            <div class="form-text" id="torg-up-ak-roles-hint">${t.text("user-profile.api-key.roles.hint")}</div>
        </fieldset>
        <div class="mb-3">
            <label class="form-label" for="torg-up-ak-expires">${t.text("user-profile.field.expires")}</label>
            <input class="form-control${view.expiresInvalid() ? " is-invalid" : ""}" id="torg-up-ak-expires" name="expires" type="date"
                   value="${view.expires()}" min="${view.minDate()}" max="${view.maxDate()}" required aria-describedby="${fieldErrors.describedBy("torg-up-ak-expires", "torg-up-ak-expires-hint")}"
                   aria-invalid="${view.expiresInvalid() ? "true" : "false"}">
            @template.torg.user-profile.fieldError(errors = fieldErrors, id = "torg-up-ak-expires")
            <div class="form-text" id="torg-up-ak-expires-hint">${view.expiresHint()}</div>
        </div>
    @else
        <dl class="row">
            <dt class="col-sm-3">${t.text("user-profile.field.description")}</dt><dd class="col-sm-9">${view.description()}</dd>
            <dt class="col-sm-3">${t.text("user-profile.field.roles")}</dt><dd class="col-sm-9">${view.keyRoles()}</dd>
            <dt class="col-sm-3">${t.text("user-profile.field.expires")}</dt><dd class="col-sm-9">${view.expires()}</dd>
        </dl>
    @endif
    @if(view.limitsRate())
        <div class="mb-3">
            <label class="form-label" for="torg-up-ak-rate-limit">${t.text("user-profile.field.rateLimit")}</label>
            <input class="form-control${view.rateLimitInvalid() ? " is-invalid" : ""}" id="torg-up-ak-rate-limit" name="rateLimit" type="number"
                   value="${view.rateLimit()}" min="-1" max="${view.maxRateLimit()}" step="1" required aria-describedby="${fieldErrors.describedBy("torg-up-ak-rate-limit", "torg-up-ak-rate-limit-hint")}"
                   aria-invalid="${view.rateLimitInvalid() ? "true" : "false"}">
            @template.torg.user-profile.fieldError(errors = fieldErrors, id = "torg-up-ak-rate-limit")
            <div class="form-text" id="torg-up-ak-rate-limit-hint">${t.text("user-profile.api-key.rate-limit.hint", view.maxRateLimit())}</div>
        </div>
    @endif
    <div class="d-flex flex-wrap gap-2">
        <button type="submit" class="btn btn-primary"><i class="bi ${view.isNew() ? "bi-plus-lg" : "bi-check-lg"} me-1" aria-hidden="true"></i>${view.isNew() ? t.text("user-profile.api-key.create") : t.text("user-profile.action.save")}</button>
        <a class="btn btn-outline-secondary" href="${view.cancelUrl()}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("user-profile.action.cancel")}</a>
    </div>
</form>
