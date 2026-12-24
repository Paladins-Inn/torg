<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The form to create or change a decision point (ADR-062), for ORGA and ADMIN. The earliest start and the target are
     date fields in the zone of the user (ADR-044). The image is an image of the shared image function (ADR-042): the id
     or the address /images/<id> of a stored image, or a new upload. The factions of a rated decision point no longer
     change. --%>
@param de.paladinsinn.torg.dcis.web.model.DecisionPointFormView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), title = view.create() ? t.text("decision-point.form.new") : t.text("decision-point.form.edit"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi ${view.create() ? "bi-plus-lg" : "bi-pencil"} me-2" aria-hidden="true"></i>${view.create() ? t.text("decision-point.form.new") : t.text("decision-point.form.edit")}</h1>
    </div>
    @template.dcis.fragments.errors(errors = view.errors(), t = t)

    <form method="post" action="${view.action()}" enctype="multipart/form-data" novalidate>
        @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
        @if(view.version() != null)<input type="hidden" name="version" value="${view.version()}">@endif
        <div class="mb-3">
            <label class="form-label" for="f-name">${t.text("decision-point.name")}</label>
            <input class="form-control" id="f-name" name="name" type="text" maxlength="100" value="${view.name()}" required>
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-short-description">${t.text("decision-point.short-description")}</label>
            <input class="form-control" id="f-short-description" name="shortDescription" type="text" maxlength="500" value="${view.shortDescription()}" required>
        </div>
        <div class="row g-3 mb-3">
            <div class="col-12 col-md-6">
                <label class="form-label" for="f-earliest-start">${t.text("decision-point.earliest-start")}</label>
                <input class="form-control" id="f-earliest-start" name="earliestStart" type="date" value="${view.earliestStart()}" required
                       aria-describedby="f-earliest-start-hint">
                <div class="form-text" id="f-earliest-start-hint">${t.text("decision-point.earliest-start.hint")}</div>
            </div>
            <div class="col-12 col-md-6">
                <label class="form-label" for="f-target">${t.text("decision-point.target")}</label>
                <input class="form-control" id="f-target" name="target" type="date" value="${view.target()}" required
                       aria-describedby="f-target-hint">
                <div class="form-text" id="f-target-hint">${t.text("decision-point.target.hint")}</div>
            </div>
        </div>
        <fieldset class="mb-3" aria-describedby="f-factions-hint">
            <legend class="form-label fs-6">${t.text("decision-point.factions")}</legend>
            @for(var option : view.factions())
                <div class="form-check form-check-inline">
                    <input class="form-check-input" type="checkbox" name="factions" id="f-faction-${option.value()}" value="${option.value()}"
                           checked="${option.selected()}" disabled="${view.factionsLocked()}">
                    <label class="form-check-label" for="f-faction-${option.value()}">${option.label()}</label>
                    @if(view.factionsLocked() && option.selected())<input type="hidden" name="factions" value="${option.value()}">@endif
                </div>
            @endfor
            <div class="form-text" id="f-factions-hint">${view.factionsLocked() ? t.text("decision-point.factions.locked") : t.text("decision-point.factions.hint")}</div>
        </fieldset>
        <div class="mb-3">
            <label class="form-label" for="f-long-text">${t.text("decision-point.long-text")}</label>
            <textarea class="form-control" id="f-long-text" name="longText" rows="10" maxlength="20000" aria-describedby="f-long-text-hint">${view.longText()}</textarea>
            <div class="form-text" id="f-long-text-hint">${t.text("decision-point.long-text.hint")}</div>
        </div>
        <fieldset class="mb-3">
            <legend class="form-label fs-6">${t.text("image.heading")}</legend>
            <div class="dcis-image-field">
                <div class="dcis-portrait dcis-image-preview mb-3">
                    @if(view.imageSrc() != null)
                        <img src="${view.imageSrc()}" alt="${t.text("image.alt", view.name())}">
                    @else
                        <i class="bi bi-image" aria-hidden="true"></i>
                    @endif
                </div>
                <div class="mb-3">
                    <label class="form-label" for="f-image-file"><i class="bi bi-upload me-1" aria-hidden="true"></i>${t.text("image.upload")}</label>
                    <input class="form-control" id="f-image-file" name="imageFile" type="file" accept="image/png,image/jpeg,image/webp" aria-describedby="f-image-file-hint">
                    <div class="form-text" id="f-image-file-hint">${t.text("image.upload.hint")}</div>
                </div>
                <div class="mb-3">
                    <label class="form-label" for="f-image">${t.text("decision-point.image.stored")}</label>
                    <input class="form-control" id="f-image" name="image" type="text" value="${view.image()}" placeholder="/images/…" aria-describedby="f-image-hint">
                    <div class="form-text" id="f-image-hint">${t.text("decision-point.image.stored.hint")}</div>
                </div>
                @if(view.image() != null && !view.image().isBlank())
                    <div class="form-check mb-3">
                        <input class="form-check-input" id="f-image-remove" name="removeImage" type="checkbox" value="true">
                        <label class="form-check-label" for="f-image-remove">${t.text("image.remove")}</label>
                    </div>
                @endif
            </div>
        </fieldset>
        <div class="mb-3">
            <label class="form-label" for="f-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control" id="f-history-entry" name="historyEntry" type="text" maxlength="5000" value="${view.historyEntry()}">
        </div>
        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("action.save")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}">${t.text("action.cancel")}</a>
        </div>
    </form>
`)
