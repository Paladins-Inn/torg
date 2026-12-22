<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.MissionDetailView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), title = view.name(), content = @`
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-map me-2" aria-hidden="true"></i>${view.name()}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("operative.id")}</span> <code>${view.id()}</code></span>
        @if(view.deleted())<span class="badge text-bg-secondary">${t.text("activity.deleted")}</span>@endif
    </div>
    @template.dcis.fragments.errors(errors = view.errors(), t = t)

    <ul class="nav nav-tabs mb-4" id="dcis-detail-tabs" role="tablist">
        <li class="nav-item" role="presentation">
            <button class="nav-link active" id="dcis-tab-details" data-bs-toggle="tab" data-bs-target="#dcis-pane-details"
                    type="button" role="tab" aria-controls="dcis-pane-details" aria-selected="true">${t.text("detail.tab.details")}</button>
        </li>
        @if(view.signedIn())
            <li class="nav-item" role="presentation">
                <button class="nav-link" id="dcis-tab-briefings" data-bs-toggle="tab" data-bs-target="#dcis-pane-briefings"
                        type="button" role="tab" aria-controls="dcis-pane-briefings" aria-selected="false">${t.text("mission.tab.briefings")}</button>
            </li>
        @endif
        <li class="nav-item" role="presentation">
            <button class="nav-link" id="dcis-tab-history" data-bs-toggle="tab" data-bs-target="#dcis-pane-history"
                    type="button" role="tab" aria-controls="dcis-pane-history" aria-selected="false"
                    hx-get="${view.url()}/history" hx-trigger="click once" hx-target="#dcis-history-slot"
                    hx-swap="innerHTML">${t.text("detail.tab.history")}</button>
        </li>
    </ul>

    <div class="tab-content">
    <div class="tab-pane fade show active" id="dcis-pane-details" role="tabpanel" aria-labelledby="dcis-tab-details" tabindex="0">
        @template.dcis.fragments.titleImage(src = view.imageSrc())
        <dl class="row dcis-facts">
            <dt class="col-sm-3">${t.text("mission.start")}</dt><dd class="col-sm-9">${view.start()}</dd>
            <dt class="col-sm-3">${t.text("mission.end")}</dt><dd class="col-sm-9">${view.end()} (${view.period()})</dd>
            <dt class="col-sm-3">${t.text("mission.state")}</dt>
            <dd class="col-sm-9">@if(view.published())${t.text("mission.published")}@else${t.text("mission.draft")}@endif</dd>
            <dt class="col-sm-3">${t.text("mission.factions")}</dt>
            <dd class="col-sm-9">${view.factions().isEmpty() ? t.text("mission.factions.none") : view.factions()}</dd>
            @if(view.driveThruUrl() != null)
                <dt class="col-sm-3">${t.text("mission.drivethru")}</dt>
                <dd class="col-sm-9"><a href="${view.driveThruUrl()}" rel="noopener noreferrer nofollow" referrerpolicy="no-referrer">${view.driveThruUrl()}</a></dd>
            @endif
        </dl>
        <section class="mb-4" aria-labelledby="mission-description">
            <h2 class="h5" id="mission-description">${t.text("mission.description")}</h2>
            <div class="card"><div class="card-body dcis-text">${view.description()}</div></div>
        </section>
        <section class="mb-4" aria-labelledby="mission-criteria">
            <h2 class="h5" id="mission-criteria">${t.text("mission.criteria")}</h2>
            <dl class="row">
                <dt class="col-sm-3">${t.text("success.success")}</dt><dd class="col-sm-9 dcis-text">${view.successCriteria()}</dd>
                <dt class="col-sm-3">${t.text("success.good")}</dt><dd class="col-sm-9 dcis-text">${view.goodSuccessCriteria()}</dd>
                <dt class="col-sm-3">${t.text("success.outstanding")}</dt><dd class="col-sm-9 dcis-text">${view.outstandingSuccessCriteria()}</dd>
            </dl>
        </section>

        <div class="d-flex flex-wrap gap-2 mb-4">
            @if(view.canEdit() && !view.deleted())
                <a class="btn btn-primary" href="${view.url()}/edit"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("action.edit")}</a>
                <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#dcis-delete-modal">
                    <i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("action.delete")}
                </button>
            @endif
            @if(view.canEdit() && view.deleted())
                <form method="post" action="${view.url()}/restore">
                    @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                    <button type="submit" class="btn btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}</button>
                </form>
            @endif
            @if(view.canCreateBriefing())
                <a class="btn btn-outline-primary" href="${view.frame().url("/briefings/new")}?mission=${view.id()}"><i class="bi bi-megaphone me-1" aria-hidden="true"></i>${t.text("briefing.action.new")}</a>
            @endif
        </div>

        @if(!view.assignableFactions().isEmpty())
            <section class="mb-4" aria-labelledby="mission-assign">
                <h2 class="h5" id="mission-assign">${t.text("mission.assign.heading")}</h2>
                <form method="post" action="${view.url()}/assign-factions" class="d-flex flex-wrap gap-3 align-items-end">
                    @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                    <fieldset>
                        <legend class="form-label fs-6">${t.text("mission.factions")}</legend>
                        @for(var option : view.assignableFactions())
                            <div class="form-check form-check-inline">
                                <input class="form-check-input" type="checkbox" name="factions" id="assign-${option.value()}" value="${option.value()}">
                                <label class="form-check-label" for="assign-${option.value()}">${option.label()}</label>
                            </div>
                        @endfor
                    </fieldset>
                    <button type="submit" class="btn btn-outline-primary">${t.text("mission.assign.submit")}</button>
                </form>
            </section>
        @endif
    </div>

    @if(view.signedIn())
        <div class="tab-pane fade" id="dcis-pane-briefings" role="tabpanel" aria-labelledby="dcis-tab-briefings" tabindex="0">
            <section class="mb-4" aria-labelledby="mission-briefings">
                <h2 class="h5" id="mission-briefings">${t.text("mission.tab.briefings")}</h2>
                @if(view.briefings().isEmpty())
                    <p class="text-muted">${t.text("mission.briefings.empty")}</p>
                @else
                    <div class="dcis-tile-grid dcis-tile-grid-wide">
                        @for(var tile : view.briefings())
                            @template.dcis.fragments.briefingTile(tile = tile, t = t)
                        @endfor
                    </div>
                @endif
            </section>
            <section class="mb-4" aria-labelledby="mission-operatives">
                <h2 class="h5" id="mission-operatives">${t.text("mission.operatives")}</h2>
                @if(view.operatives().isEmpty())
                    <p class="text-muted">${t.text("mission.operatives.empty")}</p>
                @else
                    <div class="dcis-tile-grid">
                        @for(var tile : view.operatives())
                            @template.dcis.fragments.participantTile(tile = tile, t = t)
                        @endfor
                    </div>
                @endif
            </section>
            <section class="mb-4" aria-labelledby="mission-commanders">
                <h2 class="h5" id="mission-commanders">${t.text("mission.commanders")}</h2>
                @if(view.commanders().isEmpty())
                    <p class="text-muted">${t.text("mission.commanders.empty")}</p>
                @else
                    <ul class="list-inline">
                        @for(var commander : view.commanders())
                            <li class="list-inline-item"><a class="btn btn-sm btn-outline-secondary" href="${commander.url()}"><i class="bi bi-person-gear me-1" aria-hidden="true"></i>${commander.label()}</a></li>
                        @endfor
                    </ul>
                @endif
            </section>
        </div>
    @endif
    <div class="tab-pane fade" id="dcis-pane-history" role="tabpanel" aria-labelledby="dcis-tab-history" tabindex="0">
        <div id="dcis-history-slot" aria-live="polite"></div>
    </div>
    </div>

    @if(view.canEdit() && !view.deleted())
        @template.dcis.fragments.confirmModal(modalId = "dcis-delete-modal", action = view.url() + "/delete", csrf = csrf,
            title = t.text("mission.confirm.delete.title"), text = t.text("mission.confirm.delete.text"),
            confirm = t.text("action.delete"), cancel = t.text("action.cancel"), danger = true)
    @endif
`)
