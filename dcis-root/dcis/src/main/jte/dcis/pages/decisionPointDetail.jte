<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The detail page of a decision point with its tabs (ADR-062). Readers who do not read everything see the tabs
     Details, Missions, and Evaluation of a rated decision point (decisions D5, D6, and F44). ORGA, JUDGE, and ADMIN
     also see the reports, the notes to operatives (a secret link), the rows of the debriefs and reports, and their
     operatives. The long text is sanitised HTML of the shared Markdown renderer. --%>
@param de.paladinsinn.torg.dcis.web.model.DecisionPointDetailView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
!{var a = view.activeTab();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = view.name(), content = @`
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-signpost-split me-2" aria-hidden="true"></i>${view.name()}</h1>
        <span class="badge ${view.state().equals("rated") ? "text-bg-success" : view.state().equals("due") ? "text-bg-warning" : "text-bg-secondary"}">${view.stateLabel()}</span>
        @if(view.deleted())<span class="badge text-bg-secondary">${t.text("activity.deleted")}</span>@endif
    </div>
    @template.dcis.fragments.errors(errors = view.errors(), t = t)

    <ul class="nav nav-tabs mb-4" id="dcis-detail-tabs" role="tablist">
        <li class="nav-item" role="presentation">
            <button class="nav-link${a.equals("details") ? " active" : ""}" id="dcis-tab-details" data-bs-toggle="tab" data-bs-target="#dcis-pane-details"
                    type="button" role="tab" aria-controls="dcis-pane-details" aria-selected="${a.equals("details") ? "true" : "false"}">${t.text("detail.tab.details")}</button>
        </li>
        <li class="nav-item" role="presentation">
            <button class="nav-link${a.equals("missions") ? " active" : ""}" id="dcis-tab-missions" data-bs-toggle="tab" data-bs-target="#dcis-pane-missions"
                    type="button" role="tab" aria-controls="dcis-pane-missions" aria-selected="${a.equals("missions") ? "true" : "false"}">${t.text("decision-point.tab.missions")}</button>
        </li>
        @if(view.readsAll())
        <li class="nav-item" role="presentation">
            <button class="nav-link${a.equals("reports") ? " active" : ""}" id="dcis-tab-reports" data-bs-toggle="tab" data-bs-target="#dcis-pane-reports"
                    type="button" role="tab" aria-controls="dcis-pane-reports" aria-selected="${a.equals("reports") ? "true" : "false"}">${t.text("decision-point.tab.reports")}</button>
        </li>
        @endif
        @if(view.readsAll())
        <li class="nav-item" role="presentation">
            <button class="nav-link${a.equals("notes") ? " active" : ""}" id="dcis-tab-notes" data-bs-toggle="tab" data-bs-target="#dcis-pane-notes"
                    type="button" role="tab" aria-controls="dcis-pane-notes" aria-selected="${a.equals("notes") ? "true" : "false"}">${t.text("decision-point.tab.notes")}</button>
        </li>
        @endif
        <li class="nav-item" role="presentation">
            <button class="nav-link${a.equals("evaluation") ? " active" : ""}" id="dcis-tab-evaluation" data-bs-toggle="tab" data-bs-target="#dcis-pane-evaluation"
                    type="button" role="tab" aria-controls="dcis-pane-evaluation" aria-selected="${a.equals("evaluation") ? "true" : "false"}">${t.text("decision-point.tab.evaluation")}</button>
        </li>
        @if(view.readsAll())
        <li class="nav-item" role="presentation">
            <button class="nav-link${a.equals("rows") ? " active" : ""}" id="dcis-tab-rows" data-bs-toggle="tab" data-bs-target="#dcis-pane-rows"
                    type="button" role="tab" aria-controls="dcis-pane-rows" aria-selected="${a.equals("rows") ? "true" : "false"}">${t.text("decision-point.tab.rows")}</button>
        </li>
        @endif
        @if(view.readsAll())
        <li class="nav-item" role="presentation">
            <button class="nav-link${a.equals("operatives") ? " active" : ""}" id="dcis-tab-operatives" data-bs-toggle="tab" data-bs-target="#dcis-pane-operatives"
                    type="button" role="tab" aria-controls="dcis-pane-operatives" aria-selected="${a.equals("operatives") ? "true" : "false"}">${t.text("decision-point.tab.operatives")}</button>
        </li>
        @endif
    </ul>

    <div class="tab-content">
    <div class="tab-pane fade${a.equals("details") ? " show active" : ""}" id="dcis-pane-details" role="tabpanel" aria-labelledby="dcis-tab-details" tabindex="0">
        @template.dcis.fragments.titleImage(image = view.image())
        @if(view.shortDescription() != null)<p class="lead">${view.shortDescription()}</p>@endif
        <dl class="row dcis-facts">
            @template.dcis.fragments.ced(t = t, ced = view.ced(), mode = "facts")
            <dt class="col-sm-3">${t.text("decision-point.state")}</dt><dd class="col-sm-9" data-state="${view.state()}">${view.stateLabel()}</dd>
            <dt class="col-sm-3">${t.text("decision-point.earliest-start")}</dt><dd class="col-sm-9 small text-muted">${view.earliestStart()}</dd>
            <dt class="col-sm-3">${t.text("decision-point.target")}</dt><dd class="col-sm-9 small text-muted">${view.target()}</dd>
            @if(view.rated() != null)
                <dt class="col-sm-3">${t.text("decision-point.rated")}</dt><dd class="col-sm-9">${view.rated()}</dd>
            @endif
            <dt class="col-sm-3">${t.text("decision-point.factions")}</dt><dd class="col-sm-9">${view.factions()}</dd>
        </dl>
        <section class="mb-4" aria-labelledby="dcis-dp-history">
            <h2 class="h5" id="dcis-dp-history">${t.text("decision-point.long-text")}</h2>
            @if(view.longTextHtml() != null)
                <div class="card"><div class="card-body dcis-text dcis-article">$unsafe{view.longTextHtml()}</div></div>
            @else
                <p class="text-muted">${t.text("decision-point.long-text.empty")}</p>
            @endif
        </section>
        <section class="mb-4" aria-labelledby="dcis-dp-awards">
            <h2 class="h5" id="dcis-dp-awards">${t.text("decision-point.awards")}</h2>
            @if(view.awards().isEmpty())
                <p class="text-muted">${t.text("decision-point.awards.empty")}</p>
            @else
                <div class="table-responsive">
                    <table class="table table-sm w-auto dcis-award-table">
                        <caption class="visually-hidden">${t.text("decision-point.awards")}</caption>
                        <thead><tr>
                            <th scope="col">${t.text("decision-point.column.faction")}</th>
                            <th scope="col" class="text-end">${t.text("decision-point.column.xp")}</th>
                            <th scope="col" class="text-end">${t.text("decision-point.column.balance-after")}</th>
                        </tr></thead>
                        <tbody>
                            @for(var award : view.awards())
                                <tr>
                                    <th scope="row"><a href="${award.url()}">${award.faction()}</a></th>
                                    <td class="text-end">${award.xp()}</td>
                                    <td class="text-end">${award.balanceAfter()}</td>
                                </tr>
                            @endfor
                        </tbody>
                    </table>
                </div>
            @endif
        </section>

        @if(view.canManage())
            <div class="d-flex flex-wrap gap-2 mb-4">
                @if(!view.deleted())
                    <a class="btn btn-primary" href="${view.url()}/edit"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("action.edit")}</a>
                    @if(view.canRate())
                        <a class="btn btn-outline-primary" href="${view.url()}/rate"><i class="bi bi-trophy me-1" aria-hidden="true"></i>${t.text("decision-point.action.rate")}</a>
                    @endif
                    <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#dcis-delete-modal">
                        <i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("action.delete")}
                    </button>
                @else
                    <button type="button" class="btn btn-outline-primary" data-bs-toggle="modal" data-bs-target="#dcis-restore-modal">
                        <i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}
                    </button>
                @endif
            </div>
        @endif
    </div>
    <div class="tab-pane fade${a.equals("missions") ? " show active" : ""}" id="dcis-pane-missions" role="tabpanel" aria-labelledby="dcis-tab-missions" tabindex="0">
        <h2 class="h5 visually-hidden">${t.text("decision-point.tab.missions")}</h2>
        @template.dcis.fragments.decisionPointLinks(view = view.missions())
    </div>
    @if(view.readsAll())
    <div class="tab-pane fade${a.equals("reports") ? " show active" : ""}" id="dcis-pane-reports" role="tabpanel" aria-labelledby="dcis-tab-reports" tabindex="0">
        <h2 class="h5 visually-hidden">${t.text("decision-point.tab.reports")}</h2>
        @template.dcis.fragments.decisionPointLinks(view = view.reports())
    </div>
    @endif
    @if(view.readsAll())
    <div class="tab-pane fade${a.equals("notes") ? " show active" : ""}" id="dcis-pane-notes" role="tabpanel" aria-labelledby="dcis-tab-notes" tabindex="0">
        <h2 class="h5 visually-hidden">${t.text("decision-point.tab.notes")}</h2>
        <p class="small text-muted"><i class="bi bi-incognito me-1" aria-hidden="true"></i>${t.text("decision-point.notes.secret")}</p>
        @template.dcis.fragments.decisionPointLinks(view = view.notes())
    </div>
    @endif
    <div class="tab-pane fade${a.equals("evaluation") ? " show active" : ""}" id="dcis-pane-evaluation" role="tabpanel" aria-labelledby="dcis-tab-evaluation" tabindex="0">
        <h2 class="h5 visually-hidden">${t.text("decision-point.tab.evaluation")}</h2>
        @template.dcis.fragments.decisionPointEvaluation(view = view.evaluation(), t = t)
    </div>
    @if(view.readsAll())
    <div class="tab-pane fade${a.equals("rows") ? " show active" : ""}" id="dcis-pane-rows" role="tabpanel" aria-labelledby="dcis-tab-rows" tabindex="0">
        <h2 class="h5 visually-hidden">${t.text("decision-point.tab.rows")}</h2>
        @template.dcis.fragments.decisionPointOutcomes(view = view.rows())
    </div>
    @endif
    @if(view.readsAll())
    <div class="tab-pane fade${a.equals("operatives") ? " show active" : ""}" id="dcis-pane-operatives" role="tabpanel" aria-labelledby="dcis-tab-operatives" tabindex="0">
        <h2 class="h5 visually-hidden">${t.text("decision-point.tab.operatives")}</h2>
        @template.dcis.fragments.decisionPointOutcomes(view = view.operatives())
    </div>
    @endif
    </div>

    @if(view.canManage() && !view.deleted())
        @template.dcis.fragments.confirmModal(modalId = "dcis-delete-modal", action = view.url() + "/delete", csrf = csrf,
            title = t.text("decision-point.confirm.delete.title"), text = t.text("decision-point.confirm.delete.text"),
            confirm = t.text("action.delete"), icon = "trash", cancel = t.text("action.cancel"), danger = true)
    @endif
    @if(view.canManage() && view.deleted())
        @template.dcis.fragments.confirmModal(modalId = "dcis-restore-modal", action = view.url() + "/restore", csrf = csrf,
            title = t.text("decision-point.confirm.restore.title"), text = t.text("decision-point.confirm.restore.text"),
            confirm = t.text("action.restore"), icon = "arrow-counterclockwise", cancel = t.text("action.cancel"), danger = false)
    @endif
`)
