<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.FactionFormView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
!{var heading = view.create() ? t.text("factions.form.new.heading") : t.text("factions.form.edit.heading");}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = heading, content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0">
            <i class="bi ${view.create() ? "bi-plus-lg" : "bi-pencil"} me-2" aria-hidden="true"></i>${heading}
        </h1>
        @if(!view.create())
            <span class="dcis-id"><span class="text-muted">${t.text("factions.id")}</span> <code>${view.id()}</code></span>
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

    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links(), heading = t.text("factions.form.errors"))

    <form method="post" action="${view.action()}" novalidate>
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        @if(view.version() != null)
            <%-- The version the form was opened with; the server refuses the form if the faction changed since
                 (to-do 37). It is never shown. --%>
            <input type="hidden" name="version" value="${view.version()}">
        @endif
        @if(view.create())
            <div class="mb-3">
                <label class="form-label" for="f-slug">${t.text("factions.slug")} @template.dcis.fragments.required(t = t)</label>
                <input class="form-control${fieldErrors.css("f-slug")}" id="f-slug" name="slug" type="text" value="${view.slug()}" required
                       maxlength="${view.slugMaxLength()}" autocapitalize="none" spellcheck="false"
                       aria-invalid="${fieldErrors.invalid("f-slug")}" aria-describedby="${fieldErrors.describedBy("f-slug", "f-slug-help")}">
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-slug")
                <div class="form-text" id="f-slug-help">${t.text("factions.slug.hint")}</div>
            </div>
            <div class="mb-3">
                <label class="form-label" for="f-cosm">${t.text("factions.cosm")} @template.dcis.fragments.required(t = t)</label>
                <select class="form-select${fieldErrors.css("f-cosm")}" id="f-cosm" name="cosm" required
                        aria-invalid="${fieldErrors.invalid("f-cosm")}" aria-describedby="${fieldErrors.describedBy("f-cosm", "f-cosm-help")}">
                    @for(var option : view.cosms())
                        <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                    @endfor
                </select>
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-cosm")
                <div class="form-text" id="f-cosm-help">${t.text("factions.cosm.hint")}</div>
            </div>
        @else
            <dl class="row dcis-facts">
                <dt class="col-sm-3">${t.text("factions.slug")}</dt><dd class="col-sm-9"><code>${view.slug()}</code></dd>
                <dt class="col-sm-3">${t.text("factions.cosm")}</dt><dd class="col-sm-9">@template.dcis.fragments.cosmBadge(cosm = view.cosmBadge())</dd>
                <dt class="col-sm-3">${t.text("factions.cosm-id")}</dt><dd class="col-sm-9"><code>${view.cosmId()}</code></dd>
                <dt class="col-sm-3">${t.text("factions.created")}</dt><dd class="col-sm-9">${view.created() == null || view.created().isEmpty() ? t.text("operative.none") : view.created()}</dd>
                <dt class="col-sm-3">${t.text("factions.modified")}</dt><dd class="col-sm-9">${view.modified() == null || view.modified().isEmpty() ? t.text("operative.none") : view.modified()}</dd>
            </dl>
        @endif
        <div class="mb-3">
            <label class="form-label" for="f-name">${t.text("factions.name")} @template.dcis.fragments.required(t = t)</label>
            <input class="form-control${fieldErrors.css("f-name")}" id="f-name" name="name" type="text" value="${view.name()}" maxlength="100" required
                   aria-invalid="${fieldErrors.invalid("f-name")}" aria-describedby="${fieldErrors.describedBy("f-name", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-name")
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-system-name">${t.text("factions.system-name")}</label>
            <input class="form-control${fieldErrors.css("f-system-name")}" id="f-system-name" name="systemName" type="text" value="${view.systemName()}"
                   maxlength="100"
                   aria-invalid="${fieldErrors.invalid("f-system-name")}" aria-describedby="${fieldErrors.describedBy("f-system-name", "f-system-name-help")}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-system-name")
            <div class="form-text" id="f-system-name-help">${t.text("factions.system-name.hint")}</div>
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-description">${t.text("factions.description")}</label>
            <textarea class="form-control${fieldErrors.css("f-description")}" id="f-description" name="description" rows="5" maxlength="5000"
                      aria-invalid="${fieldErrors.invalid("f-description")}" aria-describedby="${fieldErrors.describedBy("f-description", null)}">${view.description()}</textarea>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-description")
        </div>
        <div class="mb-3">
            <label class="form-label" for="f-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control${fieldErrors.css("f-history-entry")}" id="f-history-entry" name="historyEntry" type="text" maxlength="5000"
                   value="${view.historyEntry()}"
                   aria-invalid="${fieldErrors.invalid("f-history-entry")}" aria-describedby="${fieldErrors.describedBy("f-history-entry", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-history-entry")
        </div>

        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("action.save")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}">${t.text("action.cancel")}</a>
            @if(view.deleteUrl() != null)
                <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#dcis-delete-modal">
                    <i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("factions.action.delete")}
                </button>
            @endif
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
    @if(view.deleteUrl() != null)
        @template.dcis.fragments.confirmModal(modalId = "dcis-delete-modal", action = view.deleteUrl(), csrf = csrf,
            title = t.text("factions.confirm.delete.title"), text = t.text("factions.confirm.delete.text"),
            confirm = t.text("factions.action.delete"), cancel = t.text("action.cancel"), danger = true)
    @endif
`)
