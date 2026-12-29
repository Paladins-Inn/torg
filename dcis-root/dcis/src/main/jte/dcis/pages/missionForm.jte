<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.MissionFormView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = view.create() ? t.text("mission.form.new") : t.text("mission.form.edit"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi ${view.create() ? "bi-plus-lg" : "bi-pencil"} me-2" aria-hidden="true"></i>${view.create() ? t.text("mission.form.new") : t.text("mission.form.edit")}</h1>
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
    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links(view.period().errorFields(t.text("mission.period") + ": ")))

    <form method="post" action="${view.action()}" enctype="multipart/form-data" novalidate>
        @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
        <%-- What the form showed: the publication state decides, and only changed factions count. --%>
        @if(!view.create())<input type="hidden" name="shownPublished" value="${String.valueOf(view.shownPublished())}">@endif
        @for(var slug : view.shownFactions())<input type="hidden" name="shownFactions" value="${slug}">@endfor
        <div class="mb-3">
            <label class="form-label" for="f-name">${t.text("mission.name")} @template.dcis.fragments.required(t = t)</label>
            <input class="form-control${fieldErrors.css("f-name")}" id="f-name" name="name" type="text" maxlength="100" value="${view.name()}" required
                   aria-invalid="${fieldErrors.invalid("f-name")}" aria-describedby="${fieldErrors.describedBy("f-name", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-name")
        </div>
        @template.dcis.fragments.ced(t = t, ced = view.ced(), mode = "field", fieldErrors = fieldErrors)
        <div class="mb-3">
            <label class="form-label" for="f-start">${t.text("mission.start")} @template.dcis.fragments.required(t = t)</label>
            <input class="form-control${fieldErrors.css("f-start")}" id="f-start" name="start" type="date" value="${view.start()}" required
                   aria-invalid="${fieldErrors.invalid("f-start")}" aria-describedby="${fieldErrors.describedBy("f-start", "f-start-hint")}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-start")
            <div class="form-text" id="f-start-hint">${t.text("mission.start.hint")}</div>
        </div>
        <%-- The period picker (ADR-044): months, weeks, and days. Without JavaScript the three fields work alone and the
             server shows the end after saving; with JavaScript the quick picks fill the fields, and the end follows
             every change and is announced through the live region of the layout (dcis.announce). A refused form names
             the error at each field that caused it (A11Y-16). --%>
        <fieldset class="mb-3" data-period-picker data-start="f-start" aria-describedby="f-period-help f-period-end">
            <legend class="form-label fs-6 mb-1">${t.text("mission.period")}</legend>
            <div class="row g-2">
                <div class="col-4 col-md-2">
                    <label class="form-label small" for="f-period-months">${t.text("mission.period.months")}</label>
                    !{var monthsError = view.period().monthsError();}
                    <input class="form-control${monthsError != null ? " is-invalid" : ""}" id="f-period-months" name="periodMonths" type="number" min="0" step="1"
                           inputmode="numeric" value="${view.period().months()}"
                           aria-invalid="${view.period().errorIds("months") != null ? "true" : null}"
                           aria-describedby="${view.period().errorIds("months")}">
                    @if(monthsError != null)
                        <div class="invalid-feedback" id="f-period-months-error">${monthsError}</div>
                    @endif
                </div>
                <div class="col-4 col-md-2">
                    <label class="form-label small" for="f-period-weeks">${t.text("mission.period.weeks")}</label>
                    !{var weeksError = view.period().weeksError();}
                    <input class="form-control${weeksError != null ? " is-invalid" : ""}" id="f-period-weeks" name="periodWeeks" type="number" min="0" step="1"
                           inputmode="numeric" value="${view.period().weeks()}"
                           aria-invalid="${view.period().errorIds("weeks") != null ? "true" : null}"
                           aria-describedby="${view.period().errorIds("weeks")}">
                    @if(weeksError != null)
                        <div class="invalid-feedback" id="f-period-weeks-error">${weeksError}</div>
                    @endif
                </div>
                <div class="col-4 col-md-2">
                    <label class="form-label small" for="f-period-days">${t.text("mission.period.days")}</label>
                    !{var daysError = view.period().daysError();}
                    <input class="form-control${daysError != null ? " is-invalid" : ""}" id="f-period-days" name="periodDays" type="number" min="0" step="1"
                           inputmode="numeric" value="${view.period().days()}"
                           aria-invalid="${view.period().errorIds("days") != null ? "true" : null}"
                           aria-describedby="${view.period().errorIds("days")}">
                    @if(daysError != null)
                        <div class="invalid-feedback" id="f-period-days-error">${daysError}</div>
                    @endif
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
            @if(view.period().periodError() != null)
                <div class="dcis-field-error mt-2" id="f-period-error"><i class="bi bi-exclamation-octagon-fill me-1" aria-hidden="true"></i>${view.period().periodError()}</div>
            @endif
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
            <textarea class="form-control${fieldErrors.css("f-description")}" id="f-description" name="description" rows="6" maxlength="5000"
                      aria-invalid="${fieldErrors.invalid("f-description")}" aria-describedby="${fieldErrors.describedBy("f-description", null)}">${view.description()}</textarea>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-description")
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-success">${t.text("success.success")}</label>
            <textarea class="form-control${fieldErrors.css("f-success")}" id="f-success" name="successCriteria" rows="3" maxlength="5000"
                      aria-invalid="${fieldErrors.invalid("f-success")}" aria-describedby="${fieldErrors.describedBy("f-success", null)}">${view.successCriteria()}</textarea>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-success")
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-good">${t.text("success.good")}</label>
            <textarea class="form-control${fieldErrors.css("f-good")}" id="f-good" name="goodSuccessCriteria" rows="3" maxlength="5000"
                      aria-invalid="${fieldErrors.invalid("f-good")}" aria-describedby="${fieldErrors.describedBy("f-good", null)}">${view.goodSuccessCriteria()}</textarea>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-good")
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-outstanding">${t.text("success.outstanding")}</label>
            <textarea class="form-control${fieldErrors.css("f-outstanding")}" id="f-outstanding" name="outstandingSuccessCriteria" rows="3" maxlength="5000"
                      aria-invalid="${fieldErrors.invalid("f-outstanding")}" aria-describedby="${fieldErrors.describedBy("f-outstanding", null)}">${view.outstandingSuccessCriteria()}</textarea>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-outstanding")
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-drivethru">${t.text("mission.drivethru")}</label>
            <input class="form-control${fieldErrors.css("f-drivethru")}" id="f-drivethru" name="driveThruUrl" type="text" maxlength="500" value="${view.driveThruUrl()}" placeholder="https://"
                   aria-invalid="${fieldErrors.invalid("f-drivethru")}" aria-describedby="${fieldErrors.describedBy("f-drivethru", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-drivethru")
        </div>
        @if(view.canAssignFactions())
            <fieldset class="mb-3" id="f-factions" aria-describedby="${fieldErrors.describedBy("f-factions", null)}">
                <legend class="form-label fs-6">${t.text("mission.factions")} <span class="text-muted small">(${t.text("mission.factions.required")})</span></legend>
                @for(var option : view.factions())
                    <div class="form-check form-check-inline">
                        <input class="form-check-input${fieldErrors.css("f-factions")}" type="checkbox" name="factions" id="f-faction-${option.value()}" value="${option.value()}" checked="${option.selected()}"
                           aria-invalid="${fieldErrors.invalid("f-factions")}" aria-describedby="${fieldErrors.describedBy("f-factions", null)}">
                        <label class="form-check-label" for="f-faction-${option.value()}">${option.label()}</label>
                    </div>
                @endfor
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-factions", group = true)
            </fieldset>
        @endif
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
            <input class="form-control${fieldErrors.css("f-history-entry")}" id="f-history-entry" name="historyEntry" type="text" maxlength="5000" value="${view.historyEntry()}"
                   aria-invalid="${fieldErrors.invalid("f-history-entry")}" aria-describedby="${fieldErrors.describedBy("f-history-entry", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-history-entry")
        </div>
        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("action.save")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("action.cancel")}</a>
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
                        <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("action.close")}</button>
                    </div>
                </div>
            </div>
        </div>
    @endif
    <script src="${view.frame().ctx()}/js/period-picker.js" defer></script>
`)
