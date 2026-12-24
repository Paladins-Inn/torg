<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.MissionFormView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), title = view.create() ? t.text("mission.form.new") : t.text("mission.form.edit"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi ${view.create() ? "bi-plus-lg" : "bi-pencil"} me-2" aria-hidden="true"></i>${view.create() ? t.text("mission.form.new") : t.text("mission.form.edit")}</h1>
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
    @template.dcis.fragments.errors(errors = view.errors(), t = t)

    <form method="post" action="${view.action()}" enctype="multipart/form-data" novalidate>
        @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
        @if(view.version() != null)<input type="hidden" name="version" value="${view.version()}">@endif
        <div class="mb-3">
            <label class="form-label" for="f-name">${t.text("mission.name")}</label>
            <input class="form-control" id="f-name" name="name" type="text" maxlength="100" value="${view.name()}" required>
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-start">${t.text("mission.start")}</label>
            <input class="form-control" id="f-start" name="start" type="date" value="${view.start()}" required
                   aria-describedby="f-start-hint">
            <div class="form-text" id="f-start-hint">${t.text("mission.start.hint")}</div>
        </div>
        <%-- The period picker (ADR-044): months, weeks, and days. Without JavaScript the three fields work alone and the
             server shows the end after saving; with JavaScript the quick picks fill the fields, and the end follows
             every change and is announced through the live region of the layout (dcis.announce). --%>
        <fieldset class="mb-3" data-period-picker data-start="f-start" aria-describedby="f-period-help f-period-end">
            <legend class="form-label fs-6 mb-1">${t.text("mission.period")}</legend>
            <div class="row g-2">
                <div class="col-4 col-md-2">
                    <label class="form-label small" for="f-period-months">${t.text("mission.period.months")}</label>
                    <input class="form-control" id="f-period-months" name="periodMonths" type="number" min="0" step="1"
                           inputmode="numeric" value="${view.period().months()}">
                </div>
                <div class="col-4 col-md-2">
                    <label class="form-label small" for="f-period-weeks">${t.text("mission.period.weeks")}</label>
                    <input class="form-control" id="f-period-weeks" name="periodWeeks" type="number" min="0" step="1"
                           inputmode="numeric" value="${view.period().weeks()}">
                </div>
                <div class="col-4 col-md-2">
                    <label class="form-label small" for="f-period-days">${t.text("mission.period.days")}</label>
                    <input class="form-control" id="f-period-days" name="periodDays" type="number" min="0" step="1"
                           inputmode="numeric" value="${view.period().days()}">
                </div>
            </div>
            <div class="d-flex flex-wrap gap-2 mt-2" role="group" aria-label="${t.text("mission.period.quick")}">
                <button type="button" class="btn btn-sm btn-outline-secondary" hidden data-period-quick
                        data-months="0" data-weeks="1" data-days="0">${t.text("mission.period.quick.week")}</button>
                <button type="button" class="btn btn-sm btn-outline-secondary" hidden data-period-quick
                        data-months="0" data-weeks="2" data-days="0">${t.text("mission.period.quick.weeks")}</button>
                <button type="button" class="btn btn-sm btn-outline-secondary" hidden data-period-quick
                        data-months="1" data-weeks="0" data-days="0">${t.text("mission.period.quick.month")}</button>
                <button type="button" class="btn btn-sm btn-outline-secondary" hidden data-period-quick
                        data-months="3" data-weeks="0" data-days="0">${t.text("mission.period.quick.months")}</button>
            </div>
            <div class="form-text" id="f-period-help">${t.text("mission.period.picker.hint")}</div>
            <p class="form-text mb-0" id="f-period-end" data-period-end
               data-template="${t.text("mission.period.ends", "{0}")}"
               data-unknown="${t.text("mission.period.ends.unknown")}">${view.period().endsOn()}</p>
        </fieldset>
        <div class="mb-3 form-check">
            <input class="form-check-input" id="f-published" name="published" type="checkbox" value="true" checked="${view.published()}">
            <label class="form-check-label" for="f-published">${t.text("mission.published")}</label>
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-description">${t.text("mission.description")}</label>
            <textarea class="form-control" id="f-description" name="description" rows="6" maxlength="5000">${view.description()}</textarea>
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-success">${t.text("success.success")}</label>
            <textarea class="form-control" id="f-success" name="successCriteria" rows="3" maxlength="5000">${view.successCriteria()}</textarea>
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-good">${t.text("success.good")}</label>
            <textarea class="form-control" id="f-good" name="goodSuccessCriteria" rows="3" maxlength="5000">${view.goodSuccessCriteria()}</textarea>
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-outstanding">${t.text("success.outstanding")}</label>
            <textarea class="form-control" id="f-outstanding" name="outstandingSuccessCriteria" rows="3" maxlength="5000">${view.outstandingSuccessCriteria()}</textarea>
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-drivethru">${t.text("mission.drivethru")}</label>
            <input class="form-control" id="f-drivethru" name="driveThruUrl" type="text" maxlength="500" value="${view.driveThruUrl()}" placeholder="https://">
        </div>
        @if(view.canAssignFactions())
            <fieldset class="mb-3">
                <legend class="form-label fs-6">${t.text("mission.factions")} <span class="text-muted small">(${t.text("mission.factions.required")})</span></legend>
                @for(var option : view.factions())
                    <div class="form-check form-check-inline">
                        <input class="form-check-input" type="checkbox" name="factions" id="f-faction-${option.value()}" value="${option.value()}" checked="${option.selected()}">
                        <label class="form-check-label" for="f-faction-${option.value()}">${option.label()}</label>
                    </div>
                @endfor
            </fieldset>
        @endif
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
            <input class="form-control" id="f-history-entry" name="historyEntry" type="text" maxlength="5000" value="${view.historyEntry()}">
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
    <script src="${view.frame().ctx()}/js/period-picker.js" defer></script>
`)
