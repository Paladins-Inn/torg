<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The edit form of a user profile (ADR-056): name, visibility, time zone, and blacklist; the roles are changed on the detail page. --%>
@param de.paladinsinn.torg.dcis.web.model.UserProfileFormView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
!{var heading = t.text("userProfiles.form.edit.heading");}
@template.dcis.layout.page(frame = view.frame(), title = heading, content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-pencil me-2" aria-hidden="true"></i>${heading}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("userProfiles.id")}</span> <code>${view.id()}</code></span>
        <div class="dcis-page-actions ms-auto d-flex flex-wrap gap-2">
            <button type="button" class="btn btn-sm btn-outline-secondary" data-bs-toggle="modal"
                    data-bs-target="#dcis-history-modal" hx-get="${view.historyUrl()}"
                    hx-target="#dcis-history-modal-body" hx-swap="innerHTML">
                <i class="bi bi-clock me-1" aria-hidden="true"></i>${t.text("history.heading")}
            </button>
        </div>
    </div>

    @if(!view.errors().isEmpty())
        <div class="alert alert-danger" role="alert">
            <strong>${t.text("userProfiles.form.errors")}</strong>
            <ul class="mb-0">
                @for(var error : view.errors())
                    <li>${error}</li>
                @endfor
            </ul>
        </div>
    @endif

    <form method="post" action="${view.action()}" novalidate>
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        <input type="hidden" name="version" value="${view.version()}">
        <div class="mb-3">
            <label class="form-label" for="up-name">${t.text("userProfiles.name")}</label>
            <input class="form-control" id="up-name" name="name" type="text" value="${view.name()}" maxlength="100" required>
        </div>
        <div class="form-check mb-3">
            <input class="form-check-input" type="checkbox" id="up-visible" name="publiclyVisible" value="true"
                   checked="${view.publiclyVisible()}" aria-describedby="up-visible-hint">
            <label class="form-check-label" for="up-visible">${t.text("userProfiles.visibility.public")}</label>
            <div class="form-text" id="up-visible-hint">${t.text("userProfiles.visibility.hint")}</div>
        </div>
        <%-- The time zone of the web UI (ADR-044): a long select that becomes searchable with JavaScript. --%>
        <div class="mb-3">
            <label class="form-label" for="up-time-zone">${t.text("userProfiles.timeZone")}</label>
            <select class="form-select" id="up-time-zone" name="timeZone" required aria-describedby="up-time-zone-hint">
                @for(var option : view.zones())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
            <div class="form-text" id="up-time-zone-hint">${t.text("userProfiles.timeZone.hint")}</div>
        </div>
        <div class="mb-3">
            <label class="form-label" for="up-blacklist">${t.text("userProfiles.blacklist")}</label>
            <select class="form-select" id="up-blacklist" name="blacklist" multiple size="6" aria-describedby="up-blacklist-hint">
                @for(var option : view.blacklist())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
            <div class="form-text" id="up-blacklist-hint">${t.text("userProfiles.blacklist.hint")}</div>
        </div>
        <div class="mb-3">
            <label class="form-label" for="up-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control" id="up-history-entry" name="historyEntry" type="text" maxlength="5000"
                   value="${view.historyEntry()}">
        </div>

        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("action.save")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}">${t.text("action.cancel")}</a>
        </div>
    </form>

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
`)
