<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The edit form of a user profile (ADR-064): name, the visibility and the preferred notification channel (owner and
     admin only, ADR-055) if the application shows them, time zone, and the fields of the profile extensions that the viewer edits. The roles, the Discord link, and the DriveThruRPG key change on the detail page.

     view   the form.
     t      the texts.
     fieldErrors  the errors of a refused form at their fields (A11Y-16). --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.FormView view
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t
@param de.paladinsinn.torg.core.security.web.UserProfileFieldErrors fieldErrors = de.paladinsinn.torg.core.security.web.UserProfileFieldErrors.none()

<h1 class="h4 mb-4"><i class="bi bi-pencil me-2" aria-hidden="true"></i>${t.text("user-profile.form.title")}</h1>

@template.torg.user-profile.errors(errors = view.errors(), t = t, links = fieldErrors.links())

<form method="post" action="${view.action()}" novalidate>
    @if(view.csrf() != null)
        <input type="hidden" name="${view.csrf().parameterName()}" value="${view.csrf().token()}">
    @endif
    <div class="mb-3">
        <label class="form-label" for="torg-up-name">${t.text("user-profile.field.name")}
            <span class="text-body-secondary" aria-hidden="true">(${t.text("user-profile.field.required")})</span></label>
        <input class="form-control${view.nameInvalid() ? " is-invalid" : ""}" id="torg-up-name" name="name" type="text"
               value="${view.name()}" maxlength="${view.nameMaxLength()}" required
               aria-invalid="${view.nameInvalid() ? "true" : "false"}" aria-describedby="${fieldErrors.describedBy("torg-up-name", "torg-up-name-hint")}">
        @template.torg.user-profile.fieldError(errors = fieldErrors, id = "torg-up-name")
        <div class="form-text" id="torg-up-name-hint">${t.text("user-profile.name.hint")}</div>
    </div>
    @if(view.visibilityShown())
        <div class="form-check mb-3">
            <%-- A browser sends nothing for an unchecked box; the marker tells it from a form without the box. --%>
            <input type="hidden" name="_publiclyVisible" value="on">
            <input class="form-check-input" type="checkbox" id="torg-up-visible" name="publiclyVisible" value="true"
                   checked="${view.publiclyVisible()}" aria-describedby="torg-up-visible-hint">
            <label class="form-check-label" for="torg-up-visible">${t.text("user-profile.visibility.public")}</label>
            <div class="form-text" id="torg-up-visible-hint">${t.text("user-profile.visibility.hint")}</div>
        </div>
    @endif
    <div class="mb-3">
        <label class="form-label" for="torg-up-time-zone">${t.text("user-profile.field.timeZone")}
            <span class="text-body-secondary" aria-hidden="true">(${t.text("user-profile.field.required")})</span></label>
        <select class="form-select${view.zoneInvalid() ? " is-invalid" : ""}" id="torg-up-time-zone" name="timeZone" required
                aria-describedby="${fieldErrors.describedBy("torg-up-time-zone", "torg-up-time-zone-hint")}" aria-invalid="${view.zoneInvalid() ? "true" : "false"}">
            @for(var option : view.zones())
                <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
            @endfor
        </select>
        @template.torg.user-profile.fieldError(errors = fieldErrors, id = "torg-up-time-zone")
        <div class="form-text" id="torg-up-time-zone-hint">${t.text("user-profile.timeZone.hint")}</div>
    </div>
    @if(view.channel() != null)
        <fieldset class="mb-3" id="torg-up-channel" tabindex="-1"
                  aria-describedby="${fieldErrors.describedBy("torg-up-channel", view.channel().warning() != null ? "torg-up-channel-hint torg-up-channel-warning" : "torg-up-channel-hint")}">
            <legend class="form-label fs-6">${t.text("user-profile.field.preferredNotificationChannel")}</legend>
            @for(var option : view.channel().options())
                <div class="form-check">
                    <input class="form-check-input${view.channel().invalid() ? " is-invalid" : ""}" type="radio"
                           id="torg-up-channel-${option.value()}" name="preferredNotificationChannel" value="${option.value()}"
                           checked="${option.selected()}" aria-invalid="${view.channel().invalid() ? "true" : "false"}"
                           aria-describedby="${fieldErrors.describedBy("torg-up-channel", null)}">
                    <label class="form-check-label" for="torg-up-channel-${option.value()}">${option.label()}</label>
                </div>
            @endfor
            @template.torg.user-profile.fieldError(errors = fieldErrors, id = "torg-up-channel")
            <div class="form-text" id="torg-up-channel-hint">${t.text("user-profile.notification-channel.hint")}</div>
            @if(view.channel().warning() != null)
                <div class="form-text text-warning-emphasis" id="torg-up-channel-warning"><i class="bi bi-exclamation-triangle me-1" aria-hidden="true"></i>${view.channel().warning()}</div>
            @endif
        </fieldset>
    @endif
    @for(var field : view.attributes())
        <div class="mb-3">
            <label class="form-label" for="torg-up-attribute-${field.name()}">${field.label()}
                @if(field.required())
                    <span class="text-body-secondary">(${t.text("user-profile.field.required")})</span>
                @endif
            </label>
            @if(field.select())
                <select class="form-select${field.invalid() ? " is-invalid" : ""}" id="torg-up-attribute-${field.name()}"
                        name="attribute.${field.name()}" required="${field.required()}" aria-invalid="${field.invalid() ? "true" : "false"}"
                        aria-describedby="${fieldErrors.describedBy("torg-up-attribute-" + field.name(), null)}">
                    @for(var option : field.options())
                        <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                    @endfor
                </select>
            @else
                <input class="form-control${field.invalid() ? " is-invalid" : ""}" id="torg-up-attribute-${field.name()}"
                       name="attribute.${field.name()}" type="text" value="${field.value()}" maxlength="${field.maxLength()}"
                       required="${field.required()}" aria-invalid="${field.invalid() ? "true" : "false"}"
                       aria-describedby="${fieldErrors.describedBy("torg-up-attribute-" + field.name(), null)}">
            @endif
            @template.torg.user-profile.fieldError(errors = fieldErrors, id = "torg-up-attribute-" + field.name())
        </div>
    @endfor
    <div class="d-flex flex-wrap gap-2">
        <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("user-profile.action.save")}</button>
        <a class="btn btn-outline-secondary" href="${view.cancelUrl()}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("user-profile.action.cancel")}</a>
    </div>
</form>
