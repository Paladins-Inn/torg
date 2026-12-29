<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.BriefingFormView view
@param de.paladinsinn.torg.dcis.web.model.RelatedTileView related = null
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = view.create() ? t.text("briefing.form.new") : t.text("briefing.form.edit"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi ${view.create() ? "bi-plus-lg" : "bi-pencil"} me-2" aria-hidden="true"></i>${view.create() ? t.text("briefing.form.new") : t.text("briefing.form.edit")}</h1>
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
    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links())

    <form method="post" action="${view.action()}" novalidate>
        @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
        <div class="row g-4 mb-3">
        <div class="col-12 col-lg-8">
        @if(view.create())
            <div class="mb-3">
                <label class="form-label" for="f-mission">${t.text("briefing.mission")} @template.dcis.fragments.required(t = t)</label>
                <%-- The tile beside the fields follows the choice (HTMX): on a change of the select, and after the date
                     reloaded the options, which may drop the chosen mission (htmx:after:settle of the select fires only
                     when new options were swapped in, not after a failed request). Without JavaScript it shows after
                     saving. --%>
                <select class="form-select${fieldErrors.css("f-mission")}" id="f-mission" name="mission" required aria-controls="dcis-related-tile"
                        hx-get="${view.frame().url("/briefings/mission-tile")}" hx-trigger="change, htmx:after:settle"
                        hx-target="#dcis-related-tile" hx-swap="innerHTML"
                        aria-invalid="${fieldErrors.invalid("f-mission")}" aria-describedby="${fieldErrors.describedBy("f-mission", null)}">
                    <option value="">${t.text("form.choose")}</option>
                    @for(var option : view.missions())
                        <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                    @endfor
                </select>
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-mission")
            </div>
        @else
            <p><span class="text-muted">${t.text("briefing.mission")}:</span> ${view.missionName()}</p>
        @endif
        <div class="mb-3">
            <label class="form-label" for="f-faction">${t.text("field.faction")} @template.dcis.fragments.required(t = t)</label>
            <select class="form-select${fieldErrors.css("f-faction")}" id="f-faction" name="faction" required
                    aria-invalid="${fieldErrors.invalid("f-faction")}" aria-describedby="${fieldErrors.describedBy("f-faction", null)}">
                @for(var option : view.factions())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-faction")
            @if(!view.create())
                <div class="form-text">${t.text("briefing.faction.hint")}</div>
            @endif
        </div>
        @template.dcis.fragments.ced(t = t, ced = view.ced(), mode = "field", fieldErrors = fieldErrors)
        <%-- Date and time of the briefing (ADR-044): a date field, an hour and a minute select (5-minute steps), and a
             time zone select, which becomes searchable with JavaScript and works natively without it. A new briefing
             starts in the zone of the user, a stored one shows the zone in which the commander entered it. --%>
        <fieldset class="mb-3" aria-describedby="f-date-hint">
            <legend class="form-label fs-6 mb-1">${t.text("briefing.date")}</legend>
            <div class="row g-2">
                <div class="col-12 col-sm-6 col-lg-4">
                    <label class="form-label small" for="f-date">${t.text("time.date")} @template.dcis.fragments.required(t = t)</label>
                    @if(view.create())
                        <%-- The missions follow the date: only missions that have not ended at the date are offered (HTMX). --%>
                        <input class="form-control${fieldErrors.css("f-date")}" id="f-date" name="date" type="date" value="${view.date()}" required
                               aria-controls="f-mission" hx-get="${view.frame().url("/briefings/mission-options")}"
                               hx-trigger="change" hx-include="#f-mission, #f-hour, #f-minute, #f-time-zone"
                               hx-target="#f-mission" hx-swap="innerHTML"
                               aria-invalid="${fieldErrors.invalid("f-date")}" aria-describedby="${fieldErrors.describedBy("f-date", null)}">
                        @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-date")
                    @else
                        <input class="form-control${fieldErrors.css("f-date")}" id="f-date" name="date" type="date" value="${view.date()}" required
       aria-invalid="${fieldErrors.invalid("f-date")}" aria-describedby="${fieldErrors.describedBy("f-date", null)}">
@template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-date")
                    @endif
                </div>
                <div class="col-6 col-sm-3 col-lg-2">
                    <label class="form-label small" for="f-hour">${t.text("time.hour")} @template.dcis.fragments.required(t = t)</label>
                    <select class="form-select${fieldErrors.css("f-hour")}" id="f-hour" name="hour" data-searchable="false" required
                            aria-invalid="${fieldErrors.invalid("f-hour")}" aria-describedby="${fieldErrors.describedBy("f-hour", null)}">
                        @for(var option : view.hours())
                            <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                        @endfor
                    </select>
                    @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-hour")
                </div>
                <div class="col-6 col-sm-3 col-lg-2">
                    <label class="form-label small" for="f-minute">${t.text("time.minute")} @template.dcis.fragments.required(t = t)</label>
                    <select class="form-select${fieldErrors.css("f-minute")}" id="f-minute" name="minute" required
                            aria-invalid="${fieldErrors.invalid("f-minute")}" aria-describedby="${fieldErrors.describedBy("f-minute", null)}">
                        @for(var option : view.minutes())
                            <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                        @endfor
                    </select>
                    @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-minute")
                </div>
                <div class="col-12 col-lg-4">
                    <label class="form-label small" for="f-time-zone">${t.text("time.zone")} @template.dcis.fragments.required(t = t)</label>
                    <select class="form-select${fieldErrors.css("f-time-zone")}" id="f-time-zone" name="timeZone" required
                            aria-invalid="${fieldErrors.invalid("f-time-zone")}" aria-describedby="${fieldErrors.describedBy("f-time-zone", null)}">
                        @for(var option : view.zones())
                            <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                        @endfor
                    </select>
                    @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-time-zone")
                </div>
            </div>
            <div class="form-text" id="f-date-hint">${t.text("briefing.date.hint")}</div>
        </fieldset>
        <div class="mb-3">
            <label class="form-label" for="f-location">${t.text("briefing.location")} @template.dcis.fragments.required(t = t)</label>
            <input class="form-control${fieldErrors.css("f-location")}" id="f-location" name="location" type="text" maxlength="200" value="${view.location()}" required
                   aria-invalid="${fieldErrors.invalid("f-location")}" aria-describedby="${fieldErrors.describedBy("f-location", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-location")
        </div>
        <div class="row g-3 mb-3">
            <div class="col-12 col-sm-6">
                <label class="form-label" for="f-max-operatives">${t.text("field.maxOperatives")} @template.dcis.fragments.required(t = t)</label>
                <input class="form-control${fieldErrors.css("f-max-operatives")}" id="f-max-operatives" name="maxOperatives" type="number" min="1" max="99" step="1" value="${view.maxOperatives()}" required
                       aria-invalid="${fieldErrors.invalid("f-max-operatives")}" aria-describedby="${fieldErrors.describedBy("f-max-operatives", null)}">
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-max-operatives")
            </div>
            <div class="col-12 col-sm-6">
                <label class="form-label" for="f-reserved-places">${t.text("field.reservedPlaces")} @template.dcis.fragments.required(t = t)</label>
                <input class="form-control${fieldErrors.css("f-reserved-places")}" id="f-reserved-places" name="reservedPlaces" type="number" min="0" max="99" step="1" value="${view.reservedPlaces()}" required
                       aria-invalid="${fieldErrors.invalid("f-reserved-places")}" aria-describedby="${fieldErrors.describedBy("f-reserved-places", "f-reserved-places-hint")}">
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-reserved-places")
                <div class="form-text" id="f-reserved-places-hint">${t.text("briefing.places.hint")}</div>
            </div>
        </div>
        </div>
        <div class="col-12 col-lg-4">
            <div id="dcis-related-tile" class="dcis-related-tile">
                @template.dcis.fragments.relatedTile(related = related)
            </div>
        </div>
        </div>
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
`)
