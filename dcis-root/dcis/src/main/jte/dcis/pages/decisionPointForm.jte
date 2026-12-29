<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The form to create or change a decision point (ADR-062), for ORGA and ADMIN. The earliest start and the target are
     date fields in the zone of the user (ADR-044). The image is an image of the shared image function (ADR-042): the id
     or the address /images/<id> of a stored image, or a new upload. The factions of a rated decision point no longer
     change. --%>
@param de.paladinsinn.torg.dcis.web.model.DecisionPointFormView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = view.create() ? t.text("decision-point.form.new") : t.text("decision-point.form.edit"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi ${view.create() ? "bi-plus-lg" : "bi-pencil"} me-2" aria-hidden="true"></i>${view.create() ? t.text("decision-point.form.new") : t.text("decision-point.form.edit")}</h1>
    </div>
    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links())

    <form method="post" action="${view.action()}" enctype="multipart/form-data" novalidate>
        @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
        <%-- What the form showed: a rating makes the decision point public, and only changed factions count. --%>
        @if(!view.create())<input type="hidden" name="shownRated" value="${String.valueOf(view.shownRated())}">@endif
        @for(var slug : view.shownFactions())<input type="hidden" name="shownFactions" value="${slug}">@endfor
        <div class="mb-3">
            <label class="form-label" for="f-name">${t.text("decision-point.name")} @template.dcis.fragments.required(t = t)</label>
            <input class="form-control${fieldErrors.css("f-name")}" id="f-name" name="name" type="text" maxlength="100" value="${view.name()}" required
                   aria-invalid="${fieldErrors.invalid("f-name")}" aria-describedby="${fieldErrors.describedBy("f-name", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-name")
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-short-description">${t.text("decision-point.short-description")} @template.dcis.fragments.required(t = t)</label>
            <input class="form-control${fieldErrors.css("f-short-description")}" id="f-short-description" name="shortDescription" type="text" maxlength="500" value="${view.shortDescription()}" required
                   aria-invalid="${fieldErrors.invalid("f-short-description")}" aria-describedby="${fieldErrors.describedBy("f-short-description", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-short-description")
        </div>
        @template.dcis.fragments.ced(t = t, ced = view.ced(), mode = "field", fieldErrors = fieldErrors)
        <div class="row g-3 mb-3">
            <div class="col-12 col-md-6">
                <label class="form-label" for="f-earliest-start">${t.text("decision-point.earliest-start")} @template.dcis.fragments.required(t = t)</label>
                <input class="form-control${fieldErrors.css("f-earliest-start")}" id="f-earliest-start" name="earliestStart" type="date" value="${view.earliestStart()}" required
                       aria-invalid="${fieldErrors.invalid("f-earliest-start")}" aria-describedby="${fieldErrors.describedBy("f-earliest-start", "f-earliest-start-hint")}">
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-earliest-start")
                <div class="form-text" id="f-earliest-start-hint">${t.text("decision-point.earliest-start.hint")}</div>
            </div>
            <div class="col-12 col-md-6">
                <label class="form-label" for="f-target">${t.text("decision-point.target")} @template.dcis.fragments.required(t = t)</label>
                <input class="form-control${fieldErrors.css("f-target")}" id="f-target" name="target" type="date" value="${view.target()}" required
                       aria-invalid="${fieldErrors.invalid("f-target")}" aria-describedby="${fieldErrors.describedBy("f-target", "f-target-hint")}">
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-target")
                <div class="form-text" id="f-target-hint">${t.text("decision-point.target.hint")}</div>
            </div>
        </div>
        <fieldset class="mb-3" id="f-factions" aria-describedby="${fieldErrors.describedBy("f-factions", "f-factions-hint")}">
            <legend class="form-label fs-6">${t.text("decision-point.factions")}</legend>
            @for(var option : view.factions())
                <div class="form-check form-check-inline">
                    <input class="form-check-input${fieldErrors.css("f-factions")}" type="checkbox" name="factions" id="f-faction-${option.value()}" value="${option.value()}"
                           checked="${option.selected()}" disabled="${view.factionsLocked()}"
                           aria-invalid="${fieldErrors.invalid("f-factions")}" aria-describedby="${fieldErrors.describedBy("f-factions", null)}">
                    <label class="form-check-label" for="f-faction-${option.value()}">${option.label()}</label>
                    @if(view.factionsLocked() && option.selected())<input type="hidden" name="factions" value="${option.value()}">@endif
                </div>
            @endfor
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-factions", group = true)
            <div class="form-text" id="f-factions-hint">${view.factionsLocked() ? t.text("decision-point.factions.locked") : t.text("decision-point.factions.hint")}</div>
        </fieldset>
        <div class="mb-3">
            <label class="form-label" for="f-long-text">${t.text("decision-point.long-text")}</label>
            <textarea class="form-control${fieldErrors.css("f-long-text")}" id="f-long-text" name="longText" rows="10" maxlength="20000"
                      aria-invalid="${fieldErrors.invalid("f-long-text")}" aria-describedby="${fieldErrors.describedBy("f-long-text", "f-long-text-hint")}">${view.longText()}</textarea>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-long-text")
            <div class="form-text" id="f-long-text-hint">${t.text("decision-point.long-text.hint")}</div>
        </div>
        <fieldset class="mb-3">
            <legend class="form-label fs-6">${t.text("image.heading")}</legend>
            @template.torg.images.imageField(view = de.paladinsinn.torg.dcis.web.ImageFieldViews.decisionPoint(t,
                view.image(), view.imageSrc(), view.name(), view.errors(), fieldErrors),
                text = de.paladinsinn.torg.dcis.web.ImageFieldViews.texts(t))
        </fieldset>
        <div class="mb-3">
            <label class="form-label" for="f-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control${fieldErrors.css("f-history-entry")}" id="f-history-entry" name="historyEntry" type="text" maxlength="5000" value="${view.historyEntry()}"
                   aria-invalid="${fieldErrors.invalid("f-history-entry")}" aria-describedby="${fieldErrors.describedBy("f-history-entry", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-history-entry")
        </div>
        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("action.save")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("action.cancel")}</a>
        </div>
    </form>
`)
