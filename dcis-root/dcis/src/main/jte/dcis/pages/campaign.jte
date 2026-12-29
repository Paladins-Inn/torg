<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The campaign (ADR-062) for ORGA and ADMIN: its name, its text, the current Core Earth Date, and the factions on both
     sides. The CED is a day of the game world, so no time zone converts it. --%>
@param de.paladinsinn.torg.dcis.web.model.CampaignFormView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
!{var input = view.input();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = t.text("campaign.heading"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-globe-americas me-2" aria-hidden="true"></i>${t.text("campaign.heading")}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("campaign.slug")}</span> <code>${view.slug()}</code></span>
        <div class="dcis-page-actions ms-auto d-flex flex-wrap gap-2">
            <button type="button" class="btn btn-sm btn-outline-secondary" data-bs-toggle="modal"
                    data-bs-target="#dcis-history-modal" hx-get="${view.frame().url("/campaign/history")}"
                    hx-target="#dcis-history-modal-body" hx-swap="innerHTML">
                <i class="bi bi-clock-history me-1" aria-hidden="true"></i>${t.text("history.heading")}
            </button>
        </div>
    </div>
    <p class="text-muted">${t.text("campaign.intro")}</p>

    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links(), heading = t.text("reports.form.errors"))

    <form method="post" action="${view.frame().url("/campaign")}" novalidate>
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        <div class="mb-3">
            <label class="form-label" for="f-ced">${t.text("campaign.ced")} @template.dcis.fragments.required(t = t)</label>
            <input class="form-control w-auto${fieldErrors.css("f-ced")}" id="f-ced" name="ced" type="date" value="${input.ced()}" required
                   aria-invalid="${fieldErrors.invalid("f-ced")}" aria-describedby="${fieldErrors.describedBy("f-ced", "f-ced-help")}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-ced")
            <div class="form-text" id="f-ced-help">${t.text("campaign.ced.hint")}</div>
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-name">${t.text("campaign.name")} @template.dcis.fragments.required(t = t)</label>
            <input class="form-control${fieldErrors.css("f-name")}" id="f-name" name="name" type="text" maxlength="100" value="${input.name()}" required
                   aria-invalid="${fieldErrors.invalid("f-name")}" aria-describedby="${fieldErrors.describedBy("f-name", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-name")
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-short-description">${t.text("campaign.short-description")}</label>
            <textarea class="form-control${fieldErrors.css("f-short-description")}" id="f-short-description" name="shortDescription" rows="4" maxlength="500"
                      aria-invalid="${fieldErrors.invalid("f-short-description")}" aria-describedby="${fieldErrors.describedBy("f-short-description", null)}">${input.shortDescription()}</textarea>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-short-description")
        </div>
        @template.dcis.fragments.campaignFactions(t = t, fieldErrors = fieldErrors, id = "f-hero-factions", name = "heroFactions", legend = t.text("campaign.hero-factions"), options = view.heroes())
        @template.dcis.fragments.campaignFactions(t = t, fieldErrors = fieldErrors, id = "f-villain-factions", name = "villainFactions", legend = t.text("campaign.villain-factions"), options = view.villains())
        <p class="form-text">${t.text("campaign.factions.hint")}</p>
        <div class="mb-3">
            <label class="form-label" for="f-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control${fieldErrors.css("f-history-entry")}" id="f-history-entry" name="historyEntry" type="text" maxlength="5000"
                   value="${input.historyEntry()}"
                   aria-invalid="${fieldErrors.invalid("f-history-entry")}" aria-describedby="${fieldErrors.describedBy("f-history-entry", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-history-entry")
        </div>
        <button type="submit" class="btn btn-primary" id="dcis-campaign-save"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("action.save")}</button>
        <p class="text-muted small mt-3">${t.text("campaign.modified")} ${view.modified()}</p>
    </form>

    @if(view.repeats())
        <section class="mt-5" aria-labelledby="dcis-campaign-repetition">
            <h2 class="h5" id="dcis-campaign-repetition">${t.text("campaign.repetition.heading")}</h2>
            <p id="dcis-campaign-repetition-hint">${t.text("campaign.repetition.hint")}</p>
            <form method="post" action="${view.frame().url("/campaign/repetition")}">
                @if(csrf != null)
                    <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                @endif
                <button type="submit" class="btn btn-outline-secondary" aria-describedby="dcis-campaign-repetition-hint"><i class="bi bi-arrow-repeat me-1" aria-hidden="true"></i>${t.text("campaign.repetition.submit")}</button>
            </form>
        </section>
    @endif

    <div class="modal fade" id="dcis-history-modal" tabindex="-1" aria-labelledby="dcis-history-modal-title" aria-hidden="true">
        <div class="modal-dialog modal-xl modal-dialog-scrollable">
            <div class="modal-content">
                <div class="modal-header">
                    <h2 class="modal-title h5" id="dcis-history-modal-title">${t.text("history.heading")}</h2>
                    <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="${t.text("action.close")}"></button>
                </div>
                <div class="modal-body" id="dcis-history-modal-body" aria-live="polite"></div>
                <div class="modal-footer">
                    <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("action.close")}</button>
                </div>
            </div>
        </div>
    </div>
`)
