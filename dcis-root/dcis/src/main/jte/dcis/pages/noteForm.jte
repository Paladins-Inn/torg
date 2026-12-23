<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.NoteFormView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), title = view.create() ? t.text("nto.form.new.heading") : t.text("nto.form.edit.heading"), content = @`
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
                    <i class="bi bi-clock me-1" aria-hidden="true"></i>${t.text("history.heading")}
                </button>
            @endif
        </div>
    </div>

    @if(!view.errors().isEmpty())
        <div class="alert alert-danger" role="alert">
            <strong>${t.text("reports.form.errors")}</strong>
            <ul class="mb-0">
                @for(var error : view.errors())
                    <li>${error}</li>
                @endfor
            </ul>
        </div>
    @endif

    <form method="post" action="${view.action()}" enctype="multipart/form-data" novalidate>
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        @if(!view.create())
            <input type="hidden" name="version" value="${view.version() == null ? "" : view.version()}">
        @endif
        <div class="mb-3">
            <label class="form-label" for="f-name">${t.text("nto.name")}</label>
            <input class="form-control" id="f-name" name="name" type="text" value="${view.name()}" required>
        </div>
        <fieldset class="mb-3">
            <legend class="form-label fs-6">${t.text("nto.factions")}</legend>
            @for(var option : view.factions())
                <div class="form-check form-check-inline">
                    <input class="form-check-input" id="f-faction-${option.value()}" name="factions" type="checkbox" value="${option.value()}" checked="${option.selected()}">
                    <label class="form-check-label" for="f-faction-${option.value()}">${option.label()}</label>
                </div>
            @endfor
            <div class="form-text">${t.text("nto.factions.hint")}</div>
        </fieldset>
        <div class="mb-3">
            <label class="form-label" for="f-description">${t.text("nto.description")}</label>
            <textarea class="form-control" id="f-description" name="description" rows="8" required>${view.description()}</textarea>
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-internal">${t.text("nto.internal-note")}</label>
            <textarea class="form-control" id="f-internal" name="internalNote" rows="3" aria-describedby="f-internal-help">${view.internalNote()}</textarea>
            <div class="form-text" id="f-internal-help">${t.text("nto.internal-note.hint")}</div>
        </div>
        <div class="row g-3 mb-3">
            <div class="col-12 col-md-4">
                <label class="form-label" for="f-publish">${t.text("nto.publish-date")}</label>
                <input class="form-control" id="f-publish" name="publishDate" type="datetime-local" value="${view.publishDate()}" required>
            </div>
            <div class="col-12 col-md-4">
                <label class="form-label" for="f-start">${t.text("nto.start")}</label>
                <input class="form-control" id="f-start" name="start" type="datetime-local" value="${view.start()}" required>
            </div>
            <div class="col-12 col-md-4">
                <label class="form-label" for="f-period">${t.text("nto.period")}</label>
                <input class="form-control" id="f-period" name="period" type="text" value="${view.period()}" required aria-describedby="f-period-help">
                <div class="form-text" id="f-period-help">${t.text("nto.period.hint")}</div>
            </div>
        </div>

        <fieldset class="mb-3">
            <legend class="form-label fs-6">${t.text("image.heading")}</legend>
            <div class="row">
                <div class="col-12 col-lg-6">
                    @template.dcis.fragments.imageField(id = "f-image", fileName = "imageFile", urlName = "imageUrl",
                        removeName = "imageRemove", url = view.imageUrl(), src = view.imageSrc(),
                        alt = t.text("image.alt", view.name()), uploadLabel = t.text("image.upload"),
                        uploadHint = t.text("image.upload.hint"), urlLabel = t.text("image.url"),
                        removeLabel = t.text("image.remove"),
                        error = view.errors().contains(t.text("error.image-invalid")) ? t.text("error.image-invalid") : null)
                </div>
            </div>
        </fieldset>

        <div class="mb-3">
            <label class="form-label" for="f-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control" id="f-history-entry" name="historyEntry" type="text" maxlength="5000"
                   value="${view.historyEntry()}">
        </div>

        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("action.save")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}">${t.text("action.cancel")}</a>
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
                        <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">${t.text("action.close")}</button>
                    </div>
                </div>
            </div>
        </div>
    @endif
`)
