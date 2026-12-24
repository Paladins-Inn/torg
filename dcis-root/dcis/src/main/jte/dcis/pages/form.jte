<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.FormView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), title = view.create() ? t.text("form.new.heading") : t.text("form.edit.heading"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0">
            <i class="bi ${view.create() ? "bi-plus-lg" : "bi-pencil"} me-2"></i>${view.create() ? t.text("form.new.heading") : t.text("form.edit.heading")}
        </h1>
        @if(!view.create())
            <span class="dcis-id"><span class="text-muted">${t.text("operative.id")}</span> <code>${view.id()}</code></span>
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
            <strong>${t.text("form.errors")}</strong>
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
        @if(view.version() != null)
            <%-- The version the form was opened with; the server refuses the form if the operative changed since
                 (to-do 37). It is never shown. --%>
            <input type="hidden" name="version" value="${view.version()}">
        @endif
        @if(view.create())
            <%-- The faction the form was shown for; the server rejects the form if the session switched since. --%>
            <input type="hidden" name="faction" value="${view.frame().faction()}">
        @endif
        <div class="row g-4 mb-4">
            <div class="col-12 col-lg-7">
                @if(!view.create())
                    <dl class="row dcis-facts">
                        <dt class="col-sm-4">${t.text("operative.player")}</dt><dd class="col-sm-8">${view.owner()}</dd>
                        <dt class="col-sm-4">${t.text("operative.status")}</dt><dd class="col-sm-8">${view.status()}</dd>
                        <dt class="col-sm-4">${t.text("operative.hired")}</dt><dd class="col-sm-8">${view.hired() == null || view.hired().isEmpty() ? t.text("operative.none") : view.hired()}</dd>
                        <dt class="col-sm-4">${t.text("operative.modified")}</dt><dd class="col-sm-8">${view.modified() == null || view.modified().isEmpty() ? t.text("operative.none") : view.modified()}</dd>
                        <dt class="col-sm-4">${t.text("operative.retired")}</dt><dd class="col-sm-8">${view.retiredAt()}</dd>
                    </dl>
                @endif
                <div class="mb-3">
                    <label class="form-label" for="f-name">${t.text("operative.name")}</label>
                    <input class="form-control${view.nameError() != null ? " is-invalid" : ""}" id="f-name" name="name" type="text" value="${view.name()}" required
                           aria-invalid="${view.nameError() != null ? "true" : null}"
                           aria-describedby="${view.nameError() != null ? "f-name-error" : null}">
                    @if(view.nameError() != null)
                        <div class="invalid-feedback" id="f-name-error">${view.nameError()}</div>
                    @endif
                </div>
                <div class="mb-3">
                    <label class="form-label" for="f-cosm">${t.text("operative.cosm")}</label>
                    <select class="form-select" id="f-cosm" name="cosm">
                        @for(var option : view.cosms())
                            <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                        @endfor
                    </select>
                </div>
                <div class="mb-3">
                    <label class="form-label" for="f-occupation">${t.text("operative.occupation")}</label>
                    <input class="form-control" id="f-occupation" name="occupation" type="text" value="${view.occupation()}">
                </div>
                <div class="mb-3">
                    <label class="form-label" for="f-xp">${t.text("operative.xp.edit")}</label>
                    @if(view.privileged())
                        <input class="form-control" id="f-xp" name="xp" type="text" inputmode="numeric" value="${view.xp()}">
                    @else
                        <input class="form-control" id="f-xp" type="text" value="${view.xp()}" disabled>
                    @endif
                </div>
        <div class="mb-3">
            <label class="form-label" for="f-description">${t.text("operative.description")}</label>
            <textarea class="form-control" id="f-description" name="description" rows="8">${view.description()}</textarea>
        </div>
            </div>
            <div class="col-12 col-lg-5">
                @template.dcis.fragments.imageField(id = "f-portrait", fileName = "portraitFile", urlName = "portraitUrl",
                    removeName = "portraitRemove", url = view.portraitUrl(), src = view.portraitSrc(),
                    alt = t.text("portrait.alt", view.name()), uploadLabel = t.text("portrait.upload"),
                    uploadHint = t.text("portrait.upload.hint"), urlLabel = t.text("portrait.url"),
                    removeLabel = t.text("portrait.remove"), icon = "bi-person-badge",
                    previewClass = "dcis-portrait dcis-portrait-large",
                    error = view.errors().contains(t.text("error.image-invalid")) ? t.text("error.image-invalid") : null)
            </div>
        </div>

        @if(view.privileged())
            <div class="mb-3">
                <label class="form-label" for="f-notes">${t.text("operative.notes.edit")}</label>
                <textarea class="form-control" id="f-notes" name="notes" rows="4">${view.notes()}</textarea>
            </div>
        @endif

        <div class="mb-3">
            <label class="form-label" for="f-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control" id="f-history-entry" name="historyEntry" type="text" maxlength="5000"
                   value="${view.historyEntry()}">
        </div>

        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1"></i>${t.text("action.save")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}">${t.text("action.cancel")}</a>
            @if(!view.create())
                @if(!view.retired())
                    <button type="button" class="btn btn-outline-warning" data-bs-toggle="modal" data-bs-target="#dcis-retire-modal">
                        <i class="bi bi-door-closed me-1"></i>${t.text("action.retire")}
                    </button>
                @endif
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
    @if(!view.create())
        @if(!view.retired())
            @template.dcis.fragments.confirmModal(modalId = "dcis-retire-modal", action = view.cancelUrl() + "/retire", csrf = csrf,
                title = t.text("confirm.retire.title"), text = t.text("confirm.retire.text"),
                confirm = t.text("action.retire"), cancel = t.text("action.cancel"), danger = false)
        @endif
    @endif
`)
