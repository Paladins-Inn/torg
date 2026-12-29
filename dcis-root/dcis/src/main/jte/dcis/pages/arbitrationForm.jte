<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The form of an arbitration (ADR-060): the start form, opened by a button "Request arbitration", names the subject
     and asks for name and claim; the edit form adds the parties and sends the judgment it showed as a hidden field. --%>
@param de.paladinsinn.torg.dcis.web.model.ArbitrationFormView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
!{var heading = view.editing() ? t.text("arbitration.form.edit.heading") : t.text("arbitration.form.start.heading");}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = heading, content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi ${view.editing() ? "bi-pencil" : "bi-bank"} me-2" aria-hidden="true"></i>${heading}</h1>
        @if(view.id() != null)
            <span class="dcis-id"><span class="text-muted">${t.text("arbitration.id")}</span> <code>${view.id()}</code></span>
        @endif
        @if(view.historyUrl() != null)
            <div class="dcis-page-actions ms-auto d-flex flex-wrap gap-2">
                <button type="button" class="btn btn-sm btn-outline-secondary" data-bs-toggle="modal"
                        data-bs-target="#dcis-history-modal" hx-get="${view.historyUrl()}"
                        hx-target="#dcis-history-modal-body" hx-swap="innerHTML">
                    <i class="bi bi-clock-history me-1" aria-hidden="true"></i>${t.text("history.heading")}
                </button>
            </div>
        @endif
    </div>

    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links(), heading = t.text("arbitration.form.errors"), id = "arb-errors")

    <dl class="row dcis-facts">
        <dt class="col-sm-3">${t.text("arbitration.subject")}</dt>
        <dd class="col-sm-9">
            @if(view.subjectUrl() != null)
                <a href="${view.subjectUrl()}">${view.subject()}</a>
            @else
                ${view.subject()}
            @endif
        </dd>
    </dl>
    @if(!view.editing())
        <p class="text-muted" id="arb-start-hint">${t.text("arbitration.form.start.hint")}</p>
    @endif

    <form method="post" action="${view.action()}" novalidate>
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        @if(view.editing())
            <input type="hidden" name="shownJudgment" value="${view.shownJudgment()}">
        @else
            <input type="hidden" name="type" value="${view.subjectType()}">
            <input type="hidden" name="subject" value="${view.subjectId()}">
            @if(view.first() != null)
                <input type="hidden" name="first" value="${view.first()}">
                <input type="hidden" name="second" value="${view.second()}">
            @endif
        @endif
        <div class="mb-3">
            <label class="form-label" for="arb-name">${t.text("arbitration.name")} @template.dcis.fragments.required(t = t)</label>
            <input class="form-control${view.isInvalid("name") ? " is-invalid" : ""}" id="arb-name" name="name" type="text"
                   value="${view.name()}" maxlength="100" required aria-describedby="${fieldErrors.describedBy("arb-name", "arb-name-hint")}"
                   aria-invalid="${view.isInvalid("name") ? "true" : "false"}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "arb-name")
            <div class="form-text" id="arb-name-hint">${t.text("arbitration.form.name.hint")}</div>
        </div>
        <div class="mb-3">
            <label class="form-label" for="arb-claim-input">${t.text("arbitration.claim")} @template.dcis.fragments.required(t = t)</label>
            <textarea class="form-control${view.isInvalid("claim") ? " is-invalid" : ""}" id="arb-claim-input" name="claim" rows="6"
                      maxlength="5000" required aria-describedby="${fieldErrors.describedBy("arb-claim-input", "arb-claim-hint")}"
                      aria-invalid="${view.isInvalid("claim") ? "true" : "false"}">${view.claim()}</textarea>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "arb-claim-input")
            <div class="form-text" id="arb-claim-hint">${t.text("arbitration.form.claim.hint")}</div>
        </div>

        @if(view.editing())
            <fieldset class="mb-3" id="arb-parties" aria-describedby="${fieldErrors.describedBy("arb-parties", "arb-parties-hint")}">
                <legend class="form-label fs-6">${t.text("arbitration.parties")}</legend>
                <div class="form-text mb-2" id="arb-parties-hint">${t.text("arbitration.form.parties.hint")}</div>
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "arb-parties", group = true)
                @for(var party : view.parties())
                    <div class="row g-2 align-items-center mb-2">
                        <input type="hidden" name="party" value="${party.profile()}">
                        <div class="col-sm-6"><label class="col-form-label" for="arb-party-${party.profile()}">${party.name()}</label></div>
                        <div class="col-sm-6">
                            <select class="form-select${view.isInvalid("parties") ? " is-invalid" : ""}" id="arb-party-${party.profile()}" name="partyRole"
                                    aria-invalid="${view.isInvalid("parties") ? "true" : "false"}"
                                    aria-describedby="${fieldErrors.describedBy("arb-party-" + party.profile(), fieldErrors.errorText("arb-parties") == null ? null : "arb-parties-error")}">
                                @for(var option : party.roles())
                                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                                @endfor
                            </select>
                            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "arb-party-" + party.profile())
                        </div>
                    </div>
                @endfor
                <div class="row g-2 align-items-end">
                    <div class="col-sm-6">
                        <label class="form-label" for="arb-new-party">${t.text("arbitration.form.party.new")}</label>
                        <select class="form-select" id="arb-new-party" name="newParty">
                            @for(var option : view.candidates())
                                <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                            @endfor
                        </select>
                    </div>
                    <div class="col-sm-6">
                        <label class="form-label" for="arb-new-party-role">${t.text("arbitration.party.role")}</label>
                        <select class="form-select" id="arb-new-party-role" name="newPartyRole">
                            @for(var option : view.roles())
                                <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                            @endfor
                        </select>
                    </div>
                </div>
            </fieldset>
        @endif

        <div class="mb-3">
            <label class="form-label" for="arb-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control${view.isInvalid("historyEntry") ? " is-invalid" : ""}" id="arb-history-entry" name="historyEntry"
                   type="text" maxlength="5000" value="${view.historyEntry()}"
                   aria-invalid="${view.isInvalid("historyEntry") ? "true" : "false"}"
                   aria-describedby="${fieldErrors.describedBy("arb-history-entry", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "arb-history-entry")
        </div>

        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${view.editing() ? t.text("action.save") : t.text("arbitration.form.start.submit")}</button>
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
