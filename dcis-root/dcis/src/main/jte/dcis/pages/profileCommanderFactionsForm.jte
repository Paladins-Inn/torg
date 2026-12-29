<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The form of the commander factions of a user profile (ADR-056, ADR-064): the factions for which the commander runs
     missions and notes to operatives; for the owner and the admins. --%>
@param de.paladinsinn.torg.dcis.web.model.ProfileCommanderFactionsFormView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
!{var heading = t.text("userProfiles.commanderFactions.form.heading", view.name());}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = heading, content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-flag me-2" aria-hidden="true"></i>${heading}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("userProfiles.id")}</span> <code>${view.id()}</code></span>
    </div>

    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links(), heading = t.text("userProfiles.form.errors"))

    <form method="post" action="${view.factions().url()}">
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        @for(var shown : view.factions().shown())<input type="hidden" name="shownFactions" value="${shown}">@endfor
        <fieldset class="mb-3" id="dcis-commander-factions" aria-describedby="${fieldErrors.describedBy("dcis-commander-factions", "dcis-commander-factions-hint")}">
            <legend class="form-label fs-6">${t.text("userProfiles.commanderFactions.heading")}</legend>
            @for(var choice : view.factions().choices())
                <div class="form-check">
                    <input class="form-check-input${fieldErrors.css("dcis-commander-factions")}" type="checkbox" id="dcis-commander-faction-${choice.slug()}" name="factions"
                           value="${choice.slug()}" checked="${choice.checked()}"
                           aria-invalid="${fieldErrors.invalid("dcis-commander-factions")}" aria-describedby="${fieldErrors.describedBy("dcis-commander-factions", null)}">
                    <label class="form-check-label" for="dcis-commander-faction-${choice.slug()}">${choice.name()}
                        <span class="${choice.cosm().cssClass()}">${choice.cosm().label()}</span></label>
                </div>
            @endfor
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "dcis-commander-factions", group = true)
            <div class="form-text" id="dcis-commander-factions-hint">${t.text("userProfiles.commanderFactions.hint")}</div>
        </fieldset>
        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("userProfiles.commanderFactions.submit")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("action.cancel")}</a>
        </div>
    </form>
`)
