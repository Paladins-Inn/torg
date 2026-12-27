<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.DebriefFormView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = view.create() ? t.text("debrief.form.new") : t.text("debrief.form.edit"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi ${view.create() ? "bi-plus-lg" : "bi-pencil"} me-2" aria-hidden="true"></i>${view.create() ? t.text("debrief.form.new") : t.text("debrief.form.edit")}</h1>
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
    <p><span class="text-muted">${t.text("debrief.briefing")}:</span> ${view.briefing()}</p>
    @template.dcis.fragments.errors(errors = view.errors(), t = t)

    <form method="post" action="${view.action()}" novalidate>
        @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
        @if(view.version() != null)<input type="hidden" name="version" value="${view.version()}">@endif
        <div class="mb-3">
            <label class="form-label" for="f-success">${t.text("debrief.success")} @template.dcis.fragments.required(t = t)</label>
            <select class="form-select" id="f-success" name="success" required>
                @for(var option : view.successes())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-description">${t.text("debrief.description")} @template.dcis.fragments.required(t = t)</label>
            <textarea class="form-control" id="f-description" name="description" rows="6" maxlength="5000" required>${view.description()}</textarea>
        </div>
        <h2 class="h5">${t.text("debrief.operatives")}</h2>
        @if(view.members().isEmpty())
            <p class="text-muted">${t.text("debrief.operatives.empty")}</p>
        @endif
        @for(var member : view.members())
            <fieldset class="border rounded p-3 mb-3">
                <legend class="fs-6 float-none w-auto px-2">${member.name()}</legend>
                <div class="mb-3">
                    <label class="form-label" for="f-success-${member.operativeId()}">${t.text("debrief.success")} @template.dcis.fragments.required(t = t)</label>
                    <select class="form-select" id="f-success-${member.operativeId()}" name="success.${member.operativeId()}" required>
                        @for(var option : member.successes())
                            <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                        @endfor
                    </select>
                </div>
                <div>
                    <label class="form-label" for="f-description-${member.operativeId()}">${t.text("debrief.description")} @template.dcis.fragments.required(t = t)</label>
                    <textarea class="form-control" id="f-description-${member.operativeId()}" name="description.${member.operativeId()}" rows="3" maxlength="5000" required>${member.description()}</textarea>
                </div>
            </fieldset>
        @endfor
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
`)
