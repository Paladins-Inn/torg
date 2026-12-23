<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.ReportFormView view
@param de.paladinsinn.torg.dcis.web.model.RelatedTileView related = null

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), title = view.create() ? t.text("reports.form.new.heading") : t.text("reports.form.edit.heading"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0">
            <i class="bi ${view.create() ? "bi-plus-lg" : "bi-pencil"} me-2" aria-hidden="true"></i>${view.create() ? t.text("reports.form.new.heading") : t.text("reports.form.edit.heading")}
        </h1>
        @if(view.historyUrl() != null)
            <span class="dcis-id"><span class="text-muted">${t.text("reports.id")}</span> <code>${view.id()}</code></span>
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
        @if(view.create())
            <%-- The faction the form was shown for; the server rejects the form if the session switched since. --%>
            <input type="hidden" name="shownFor" value="${view.frame().faction()}">
        @else
            <input type="hidden" name="version" value="${view.version() == null ? "" : view.version()}">
        @endif
        <div class="row g-4 mb-3">
            <div class="col-12 col-lg-8">
                <div class="mb-3">
                    <span class="form-label d-block">${t.text("reports.commander")}</span>
                    <a href="${view.commanderUrl()}">${view.commander()}</a>
                </div>
                <div class="mb-3">
                    <label class="form-label" for="f-name">${t.text("reports.name")}</label>
                    <input class="form-control" id="f-name" name="name" type="text" value="${view.name()}" required>
                </div>
                <%-- A new report belongs to the faction selected in the sidebar; the faction never changes (ADR-043). --%>
                <div class="mb-3">
                    <span class="form-label d-block">${t.text("reports.faction")}</span>
                    <span>${view.faction()}</span>
                </div>
                <div class="mb-3">
                    <label class="form-label" for="f-date">${t.text("reports.date")}</label>
                    <%-- The notes follow the date: only notes that are active on the day are offered (HTMX). --%>
                    <input class="form-control" id="f-date" name="date" type="datetime-local" value="${view.date()}" required
                           aria-controls="f-note"
                           hx-get="${view.frame().url("/reports/note-options")}?faction=${view.frame().faction()}"
                           hx-trigger="change" hx-include="#f-note" hx-target="#f-note" hx-swap="innerHTML">
                </div>
                <div class="mb-3">
                    <label class="form-label" for="f-success">${t.text("reports.success")}</label>
                    <select class="form-select" id="f-success" name="success">
                        @for(var option : view.successes())
                            <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                        @endfor
                    </select>
                </div>
                <div class="mb-3">
                    <label class="form-label" for="f-note">${t.text("reports.form.note")}</label>
                    <%-- The tile beside the fields follows the choice (HTMX): on a change of the select, and after the
                         date reloaded the options, which may drop the chosen note (htmx:after:settle of the select
                         fires only when new options were swapped in, not after a failed request). Without JavaScript it
                         shows after saving. --%>
                    <select class="form-select" id="f-note" name="note" aria-describedby="f-note-help"
                            aria-controls="dcis-related-tile" hx-get="${view.frame().url("/reports/note-tile")}"
                            hx-trigger="change, htmx:after:settle" hx-target="#dcis-related-tile" hx-swap="innerHTML">
                        @for(var option : view.notes())
                            <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                        @endfor
                    </select>
                    <div class="form-text" id="f-note-help">${t.text("reports.form.note.hint")}</div>
                </div>
            </div>
            <div class="col-12 col-lg-4">
                <div id="dcis-related-tile" class="dcis-related-tile" aria-live="polite">
                    @template.dcis.fragments.relatedTile(related = related)
                </div>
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
        <%-- Outside the form: the history has forms of its own, and Close keeps the unsaved changes of the form. --%>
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
