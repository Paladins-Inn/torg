<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.DebriefDetailView view
<%-- The button "Request arbitration" (ADR-060), from ArbitrationStartAdvice: the start form for a user who may challenge
     the debrief; else null. --%>
@param String arbitrationStartUrl = null

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = t.text("debrief.heading"), content = @`
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-journal-check me-2" aria-hidden="true"></i>${t.text("debrief.heading")}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("operative.id")}</span> <code>${view.id()}</code></span>
        @if(view.deleted())<span class="badge text-bg-secondary">${t.text("activity.deleted")}</span>@endif
    </div>
    @template.dcis.fragments.errors(errors = view.errors(), t = t)

    <ul class="nav nav-tabs mb-4" id="dcis-detail-tabs" role="tablist">
        <li class="nav-item" role="presentation">
            <button class="nav-link active" id="dcis-tab-details" data-bs-toggle="tab" data-bs-target="#dcis-pane-details"
                    type="button" role="tab" aria-controls="dcis-pane-details" aria-selected="true">${t.text("detail.tab.details")}</button>
        </li>
        <li class="nav-item" role="presentation">
            <button class="nav-link" id="dcis-tab-history" data-bs-toggle="tab" data-bs-target="#dcis-pane-history"
                    type="button" role="tab" aria-controls="dcis-pane-history" aria-selected="false"
                    hx-get="${view.url()}/history" hx-trigger="shown.bs.tab once" hx-target="#dcis-history-slot"
                    hx-swap="innerHTML">${t.text("detail.tab.history")}</button>
        </li>
    </ul>
    <div class="tab-content">
    <div class="tab-pane fade show active" id="dcis-pane-details" role="tabpanel" aria-labelledby="dcis-tab-details" tabindex="0">
        <dl class="row dcis-facts">
            @template.dcis.fragments.ced(t = t, ced = view.ced(), mode = "facts")
            <dt class="col-sm-3">${t.text("debrief.briefing")}</dt><dd class="col-sm-9"><a href="${view.briefingUrl()}">${view.briefing()}</a></dd>
            <dt class="col-sm-3">${t.text("debrief.success")}</dt><dd class="col-sm-9">${view.success()}</dd>
        </dl>
        <section class="mb-4" aria-labelledby="debrief-description">
            <h2 class="h5" id="debrief-description">${t.text("debrief.description")}</h2>
            <div class="card"><div class="card-body dcis-text">${view.description()}</div></div>
        </section>
        <section class="mb-4" aria-labelledby="debrief-operatives">
            <h2 class="h5" id="debrief-operatives">${t.text("debrief.operatives")}</h2>
            @if(view.entries().isEmpty())
                <p class="text-muted">${t.text("debrief.operatives.empty")}</p>
            @else
                <div class="row g-3">
                    @for(var entry : view.entries())
                        <div class="col-12 col-lg-6">
                            <div class="card h-100"><div class="card-body">
                                <h3 class="h6"><a href="${entry.operativeUrl()}">${entry.operative()}</a></h3>
                                <p class="small mb-1">${t.text("activity.success", entry.success())}</p>
                                <div class="dcis-text">${entry.description()}</div>
                            </div></div>
                        </div>
                    @endfor
                </div>
            @endif
        </section>
        @if(arbitrationStartUrl != null)
            <div class="d-flex flex-wrap gap-2 mb-4">
                <a class="btn btn-outline-warning" href="${arbitrationStartUrl}" data-dcis-arbitration-start="debrief"><i class="bi bi-bank me-1" aria-hidden="true"></i>${t.text("arbitration.action.start.debrief")}</a>
            </div>
        @endif
        @if(view.canEdit())
            <div class="d-flex flex-wrap gap-2 mb-4">
                @if(!view.deleted())
                    <a class="btn btn-primary" href="${view.url()}/edit"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("action.edit")}</a>
                    <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#dcis-delete-modal">
                        <i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("action.delete")}
                    </button>
                @else
                    <form method="post" action="${view.url()}/restore">
                        @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                        <button type="submit" class="btn btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}</button>
                    </form>
                @endif
            </div>
        @endif
    </div>
    <div class="tab-pane fade" id="dcis-pane-history" role="tabpanel" aria-labelledby="dcis-tab-history" tabindex="0">
        <div id="dcis-history-slot" aria-live="polite"></div>
    </div>
    </div>
    @if(view.canEdit() && !view.deleted())
        @template.dcis.fragments.confirmModal(modalId = "dcis-delete-modal", action = view.url() + "/delete", csrf = csrf,
            title = t.text("debrief.confirm.delete.title"), text = t.text("debrief.confirm.delete.text"),
            confirm = t.text("action.delete"), icon = "trash", cancel = t.text("action.cancel"), danger = true)
    @endif
`)
