<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.NoteDetailView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = view.name(), content = @`
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-envelope-paper me-2" aria-hidden="true"></i>${t.text("nto.detail.heading")}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("nto.id")}</span> <code>${view.id()}</code></span>
    </div>

    <ul class="nav nav-tabs mb-4" id="dcis-detail-tabs" role="tablist">
        <li class="nav-item" role="presentation">
            <button class="nav-link active" id="dcis-tab-details" data-bs-toggle="tab" data-bs-target="#dcis-pane-details"
                    type="button" role="tab" aria-controls="dcis-pane-details" aria-selected="true">${t.text("detail.tab.details")}</button>
        </li>
        <li class="nav-item" role="presentation">
            <button class="nav-link" id="dcis-tab-reports" data-bs-toggle="tab" data-bs-target="#dcis-pane-reports"
                    type="button" role="tab" aria-controls="dcis-pane-reports" aria-selected="false"
                    hx-get="${view.reportsUrl()}" hx-trigger="shown.bs.tab once" hx-target="#dcis-reports-slot"
                    hx-swap="innerHTML">${t.text("nto.tab.reports")}</button>
        </li>
        <li class="nav-item" role="presentation">
            <button class="nav-link" id="dcis-tab-history" data-bs-toggle="tab" data-bs-target="#dcis-pane-history"
                    type="button" role="tab" aria-controls="dcis-pane-history" aria-selected="false"
                    hx-get="${view.historyUrl()}" hx-trigger="shown.bs.tab once" hx-target="#dcis-history-slot"
                    hx-swap="innerHTML">${t.text("detail.tab.history")}</button>
        </li>
    </ul>

    <div class="tab-content">
    <div class="tab-pane fade show active" id="dcis-pane-details" role="tabpanel" aria-labelledby="dcis-tab-details" tabindex="0">
        @template.dcis.fragments.titleImage(image = view.image())
        <dl class="row dcis-facts">
            @template.dcis.fragments.ced(t = t, ced = view.ced(), mode = "facts")
            <dt class="col-sm-3">${t.text("nto.name")}</dt><dd class="col-sm-9">${view.name()}</dd>
            <dt class="col-sm-3">${t.text("nto.factions")}</dt>
            <dd class="col-sm-9">
                @for(var faction : view.factions())
                    <span class="badge text-bg-light border">${faction}</span>
                @endfor
            </dd>
            <dt class="col-sm-3">${t.text("nto.publish-date")}</dt><dd class="col-sm-9 small text-muted">${view.published()}</dd>
            <dt class="col-sm-3">${t.text("nto.start")}</dt><dd class="col-sm-9 small text-muted">${view.start()}</dd>
            <dt class="col-sm-3">${t.text("nto.end")}</dt><dd class="col-sm-9 small text-muted">${view.end()}</dd>
            <dt class="col-sm-3">${t.text("nto.period")}</dt><dd class="col-sm-9"><code>${view.period()}</code></dd>
            <dt class="col-sm-3">${t.text("nto.created")}</dt><dd class="col-sm-9">${view.created() == null || view.created().isEmpty() ? t.text("operative.none") : view.created()}</dd>
            <dt class="col-sm-3">${t.text("nto.modified")}</dt><dd class="col-sm-9">${view.modified() == null || view.modified().isEmpty() ? t.text("operative.none") : view.modified()}</dd>
            @if(view.deleted() != null)
                <dt class="col-sm-3">${t.text("nto.deleted")}</dt><dd class="col-sm-9">${view.deleted()}</dd>
            @endif
        </dl>
        @if(view.canEdit())
            <div class="d-flex flex-wrap gap-2 mb-4">
                @if(view.deleted() == null)
                    <a class="btn btn-primary" href="${view.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("action.edit")}</a>
                    <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#dcis-delete-modal">
                        <i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("action.delete")}
                    </button>
                @else
                    <form method="post" action="${view.restoreUrl()}">
                        @if(csrf != null)
                            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                        @endif
                        <button type="submit" class="btn btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}</button>
                    </form>
                @endif
            </div>
        @endif

        <section class="mb-4" aria-labelledby="detail-description">
            <h2 class="h5" id="detail-description">${t.text("nto.description")}</h2>
            <div class="card"><div class="card-body dcis-text">${view.description() == null ? "" : view.description()}</div></div>
        </section>

        @if(view.internalNote() != null)
            <section class="mb-4" aria-labelledby="detail-internal">
                <h2 class="h5" id="detail-internal">${t.text("nto.internal-note")}</h2>
                <p class="small text-muted">${t.text("nto.internal-note.hint")}</p>
                <div class="card"><div class="card-body dcis-text">${view.internalNote()}</div></div>
            </section>
        @endif

        @template.dcis.fragments.errors(errors = view.errors(), t = t, heading = "")

        @if(!view.assignable().isEmpty())
            <section class="mb-4" aria-labelledby="detail-assign">
                <h2 class="h5" id="detail-assign">${t.text("nto.assign.heading")}</h2>
                <form method="post" action="${view.assignUrl()}">
                    @if(csrf != null)
                        <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                    @endif
                    <fieldset class="mb-2">
                        <legend class="form-label fs-6">${t.text("nto.assign.legend")}</legend>
                        @for(var option : view.assignable())
                            <div class="form-check form-check-inline">
                                <input class="form-check-input" id="assign-${option.value()}" name="factions" type="checkbox" value="${option.value()}">
                                <label class="form-check-label" for="assign-${option.value()}">${option.label()}</label>
                            </div>
                        @endfor
                    </fieldset>
                    <button type="submit" class="btn btn-outline-primary btn-sm"><i class="bi bi-check2-circle me-1" aria-hidden="true"></i>${t.text("nto.assign.submit")}</button>
                </form>
            </section>
        @endif
    </div>
    <div class="tab-pane fade" id="dcis-pane-reports" role="tabpanel" aria-labelledby="dcis-tab-reports" tabindex="0">
        <div id="dcis-reports-slot" aria-live="polite"></div>
    </div>
    <div class="tab-pane fade" id="dcis-pane-history" role="tabpanel" aria-labelledby="dcis-tab-history" tabindex="0">
        <div id="dcis-history-slot" aria-live="polite"></div>
    </div>
    </div>

    @if(view.canEdit() && view.deleted() == null)
        @template.dcis.fragments.confirmModal(modalId = "dcis-delete-modal", action = view.deleteUrl(), csrf = csrf,
            title = t.text("nto.confirm.delete.title"), text = t.text("nto.confirm.delete.text"),
            confirm = t.text("action.delete"), icon = "trash", cancel = t.text("action.cancel"), danger = true)
    @endif
`)
