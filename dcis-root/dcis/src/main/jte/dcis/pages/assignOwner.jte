<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.AssignOwnerView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("operative.owner.heading"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-person-plus me-2" aria-hidden="true"></i>${t.text("operative.owner.heading")}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("operative.id")}</span> <code>${view.id()}</code></span>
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

    <p>${t.text("operative.owner.hint", view.name())}</p>

    <form method="post" action="${view.action()}" novalidate>
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        <%-- A fixed width, so that a searchable picker (ADR-034) does not move the button when it gets the focus. --%>
        <div class="mb-3 dcis-picker">
            <label class="form-label" for="f-owner">${t.text("operative.owner.new")}</label>
            <select class="form-select${view.ownerError() != null ? " is-invalid" : ""}" id="f-owner" name="owner" required
                    aria-invalid="${view.ownerError() != null ? "true" : null}"
                    aria-describedby="${view.ownerError() != null ? "f-owner-error" : null}">
                <option value="">${t.text("operative.owner.choose")}</option>
                @for(var option : view.candidates())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
            @if(view.ownerError() != null)
                <div class="invalid-feedback" id="f-owner-error">${view.ownerError()}</div>
            @endif
        </div>

        <div class="mb-3">
            <label class="form-label" for="f-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control" id="f-history-entry" name="historyEntry" type="text" maxlength="5000"
                   value="${view.historyEntry()}">
        </div>

        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("operative.owner.submit")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}">${t.text("action.cancel")}</a>
        </div>
    </form>
`)
