<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.NoteFormView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = view.create() ? t.text("nto.form.new.heading") : t.text("nto.form.edit.heading"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0">
            <i class="bi ${view.create() ? "bi-plus-lg" : "bi-pencil"} me-2" aria-hidden="true"></i>${view.create() ? t.text("nto.form.new.heading") : t.text("nto.form.edit.heading")}
        </h1>
        @if(view.historyUrl() != null)
            <span class="dcis-id"><span class="text-muted">${t.text("nto.id")}</span> <code>${view.id()}</code></span>
        @endif
        <div class="dcis-page-actions ms-auto d-flex flex-wrap gap-2">
            @if(view.historyUrl() != null)
                <button type="button" class="btn btn-sm btn-outline-secondary" data-bs-toggle="modal"
                        data-bs-target="#dcis-history-modal" hx-get="${view.historyUrl()}"
                        hx-target="#dcis-history-modal-body" hx-swap="innerHTML">
                    <i class="bi bi-clock-history me-1" aria-hidden="true"></i>${t.text("history.heading")}
                </button>
            @endif
        </div>
    </div>

    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links(), heading = t.text("reports.form.errors"))

    <form method="post" action="${view.action()}" enctype="multipart/form-data" novalidate>
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        @if(!view.create())
            <%-- What the form showed: another publish date refuses the change, and only changed factions count. --%>
            <input type="hidden" name="shownPublishDate" value="${view.shownPublishDate()}">
            @for(var slug : view.shownFactions())<input type="hidden" name="shownFactions" value="${slug}">@endfor
        @endif
        <div class="mb-3">
            <label class="form-label" for="f-name">${t.text("nto.name")} @template.dcis.fragments.required(t = t)</label>
            <input class="form-control${fieldErrors.css("f-name")}" id="f-name" name="name" type="text" value="${view.name()}" required
                   aria-invalid="${fieldErrors.invalid("f-name")}" aria-describedby="${fieldErrors.describedBy("f-name", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-name")
        </div>
        <fieldset class="mb-3" id="f-factions" aria-describedby="${fieldErrors.describedBy("f-factions", null)}">
            <legend class="form-label fs-6">${t.text("nto.factions")}</legend>
            @for(var option : view.factions())
                <div class="form-check form-check-inline">
                    <input class="form-check-input${fieldErrors.css("f-factions")}" id="f-faction-${option.value()}" name="factions" type="checkbox" value="${option.value()}" checked="${option.selected()}"
                           aria-invalid="${fieldErrors.invalid("f-factions")}" aria-describedby="${fieldErrors.describedBy("f-factions", null)}">
                    <label class="form-check-label" for="f-faction-${option.value()}">${option.label()}</label>
                </div>
            @endfor
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-factions", group = true)
            <div class="form-text">${t.text("nto.factions.hint")}</div>
        </fieldset>
        <div class="mb-3">
            <label class="form-label" for="f-description">${t.text("nto.description")} @template.dcis.fragments.required(t = t)</label>
            <textarea class="form-control${fieldErrors.css("f-description")}" id="f-description" name="description" rows="8" required
                      aria-invalid="${fieldErrors.invalid("f-description")}" aria-describedby="${fieldErrors.describedBy("f-description", null)}">${view.description()}</textarea>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-description")
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-internal">${t.text("nto.internal-note")}</label>
            <textarea class="form-control${fieldErrors.css("f-internal")}" id="f-internal" name="internalNote" rows="3"
                      aria-invalid="${fieldErrors.invalid("f-internal")}" aria-describedby="${fieldErrors.describedBy("f-internal", "f-internal-help")}">${view.internalNote()}</textarea>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-internal")
            <div class="form-text" id="f-internal-help">${t.text("nto.internal-note.hint")}</div>
        </div>
        @template.dcis.fragments.ced(t = t, ced = view.ced(), mode = "field", fieldErrors = fieldErrors)
        <div class="row g-3 mb-3">
            <div class="col-12 col-md-4">
                <label class="form-label" for="f-publish">${t.text("nto.publish-date")} @template.dcis.fragments.required(t = t)</label>
                <input class="form-control${fieldErrors.css("f-publish")}" id="f-publish" name="publishDate" type="date" value="${view.publishDate()}" required
                       aria-invalid="${fieldErrors.invalid("f-publish")}" aria-describedby="${fieldErrors.describedBy("f-publish", null)}">
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-publish")
            </div>
            <div class="col-12 col-md-4">
                <label class="form-label" for="f-start">${t.text("nto.start")} @template.dcis.fragments.required(t = t)</label>
                <input class="form-control${fieldErrors.css("f-start")}" id="f-start" name="start" type="date" value="${view.start()}" required
                       aria-invalid="${fieldErrors.invalid("f-start")}" aria-describedby="${fieldErrors.describedBy("f-start", null)}">
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-start")
            </div>
            <div class="col-12 col-md-4">
                <label class="form-label" for="f-period">${t.text("nto.period")} @template.dcis.fragments.required(t = t)</label>
                <input class="form-control${fieldErrors.css("f-period")}" id="f-period" name="period" type="text" value="${view.period()}" required
                       aria-invalid="${fieldErrors.invalid("f-period")}" aria-describedby="${fieldErrors.describedBy("f-period", "f-period-help")}">
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-period")
                <div class="form-text" id="f-period-help">${t.text("nto.period.hint")}</div>
            </div>
        </div>

        <fieldset class="mb-3">
            <legend class="form-label fs-6">${t.text("image.heading")}</legend>
            <div class="row">
                <div class="col-12 col-lg-6">
                    @template.torg.images.imageField(view = de.paladinsinn.torg.dcis.web.ImageFieldViews.titleImage(t,
                        view.imageUrl(), view.imageSrc(), view.name(), view.errors(), fieldErrors),
                        text = de.paladinsinn.torg.dcis.web.ImageFieldViews.texts(t))
                </div>
            </div>
        </fieldset>

        <div class="mb-3">
            <label class="form-label" for="f-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control${fieldErrors.css("f-history-entry")}" id="f-history-entry" name="historyEntry" type="text" maxlength="5000"
                   value="${view.historyEntry()}"
                   aria-invalid="${fieldErrors.invalid("f-history-entry")}" aria-describedby="${fieldErrors.describedBy("f-history-entry", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-history-entry")
        </div>

        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("action.save")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("action.cancel")}</a>
        </div>
    </form>

    @if(view.historyUrl() != null)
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
    @endif
`)
