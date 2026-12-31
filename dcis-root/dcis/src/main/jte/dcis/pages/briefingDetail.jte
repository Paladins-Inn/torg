<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.BriefingDetailView view
@param de.paladinsinn.torg.dcis.web.model.RelatedTileView related = null

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = view.missionName(), content = @`
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-megaphone me-2" aria-hidden="true"></i>${t.text("briefing.heading", view.missionName())}</h1>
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
            <button class="nav-link" id="dcis-tab-team" data-bs-toggle="tab" data-bs-target="#dcis-pane-team"
                    type="button" role="tab" aria-controls="dcis-pane-team" aria-selected="false">${t.text("briefing.tab.operatives")}</button>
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
        <div class="row g-4 mb-4">
            <div class="col-12 col-lg-8">
            <dl class="row dcis-facts">
                @template.dcis.fragments.ced(t = t, ced = view.ced(), mode = "facts")
                <dt class="col-sm-3">${t.text("briefing.mission")}</dt>
                <dd class="col-sm-9">@if(view.missionUrl() != null)<a href="${view.missionUrl()}">${view.missionName()}</a>@else${view.missionName()}@endif</dd>
                <dt class="col-sm-3">${t.text("briefing.date")}</dt><dd class="col-sm-9 small text-muted">${view.date()}@if(view.commanderDate() != null)<br><small class="text-muted">${view.commanderDate()}</small>@endif</dd>
                <dt class="col-sm-3">${t.text("briefing.location")}</dt><dd class="col-sm-9">${view.location()}</dd>
                <dt class="col-sm-3">${t.text("field.faction")}</dt><dd class="col-sm-9">${view.faction()}</dd>
                @if(view.maxOperatives() != null)
                    <dt class="col-sm-3">${t.text("field.maxOperatives")}</dt><dd class="col-sm-9">${view.maxOperatives()}</dd>
                    <dt class="col-sm-3">${t.text("field.reservedPlaces")}</dt><dd class="col-sm-9">${view.reservedPlaces()}</dd>
                    <dt class="col-sm-3">${t.text("briefing.openPlaces")}</dt><dd class="col-sm-9">${view.openPlaces()}</dd>
                @endif
                @if(view.commander() != null)
                    <dt class="col-sm-3">${t.text("briefing.commander")}</dt>
                    <dd class="col-sm-9"><a href="${view.commanderUrl()}">${view.commander()}</a></dd>
                @endif
            </dl>
            </div>
            @if(related != null && !related.empty())
                <aside class="col-12 col-lg-4" aria-label="${t.text("related.mission")}">
                    <div class="dcis-related-tile">
                        @template.dcis.fragments.relatedTile(related = related)
                    </div>
                </aside>
            @endif
        </div>

        <section class="mb-4" aria-labelledby="briefing-debrief">
            <h2 class="h5" id="briefing-debrief">${t.text("briefing.debrief")}</h2>
            @if(view.debrief() != null)
                <p>
                    <a href="${view.debrief().url()}"><i class="bi bi-journal-check me-1" aria-hidden="true"></i>${t.text("briefing.debrief.open")}</a>
                    @if(view.debrief().success() != null) - ${t.text("activity.success", view.debrief().success())}@endif
                    @if(view.debrief().deleted()) <span class="badge text-bg-secondary">${t.text("activity.deleted")}</span>@endif
                </p>
            @elseif(view.canDebrief())
                <a class="btn btn-outline-primary" href="${view.url()}/debrief/new"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${t.text("debrief.action.new")}</a>
            @else
                <p class="text-muted">${t.text("briefing.debrief.none")}</p>
            @endif
        </section>

        <div class="d-flex flex-wrap gap-2 mb-4">
            @if(view.canEdit() && !view.deleted())
                <a class="btn btn-primary" href="${view.url()}/edit"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("action.edit")}</a>
                <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#dcis-delete-modal">
                    <i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("action.delete")}
                </button>
            @endif
            @if(view.canBlockHandlers() && !view.deleted())
                <a class="btn btn-outline-secondary" href="${view.url()}/blocked-handlers"><i class="bi bi-person-x me-1" aria-hidden="true"></i>${t.text("briefing.action.blocked-handlers")}</a>
            @endif
            @if(view.canEdit() && view.deleted())
                <form method="post" action="${view.url()}/restore">
                    @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                    <button type="submit" class="btn btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}</button>
                </form>
            @endif
        </div>
    </div>

    <div class="tab-pane fade" id="dcis-pane-team" role="tabpanel" aria-labelledby="dcis-tab-team" tabindex="0">
        <h2 class="h5">${t.text("briefing.tab.operatives")}</h2>
        @if(view.team().isEmpty())
            <p class="text-muted">${t.text("briefing.team.empty")}</p>
        @else
            <div class="d-flex flex-wrap gap-4 mb-4">
                @for(var member : view.team())
                    <div class="dcis-team-member">
                        @template.dcis.fragments.participantTile(tile = member.tile(), t = t)
                        @if(member.success() != null)
                            <div class="small mt-1 dcis-team-rating"><i class="bi bi-trophy me-1" aria-hidden="true"></i>${t.text("activity.success", member.success())}</div>
                        @endif
                        @if(member.successText() != null)
                            <div class="small dcis-text dcis-team-rating-text">${member.successText()}</div>
                        @endif
                        <div class="dcis-team-actions d-flex flex-column gap-1 mt-2">
                            @if(member.canConfirm())
                                <form method="post" action="${view.url()}/confirm">
                                    @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                                    <input type="hidden" name="operative" value="${member.operativeId()}">
                                    @if(member.declined())<input type="hidden" name="shownDeclined" value="true">@endif
                                    @if(member.needsAcknowledgement())
                                        <div class="form-check small mb-1">
                                            <input class="form-check-input" type="checkbox" name="acknowledged" value="true" id="ack-${member.operativeId()}" required>
                                            <label class="form-check-label" for="ack-${member.operativeId()}">${t.text("briefing.confirm.acknowledge", member.tile().factionLabel(), view.faction())} @template.dcis.fragments.required(t = t)</label>
                                        </div>
                                    @endif
                                    <button type="submit" class="btn btn-sm btn-success w-100"><i class="bi bi-check2-circle me-1" aria-hidden="true"></i>${t.text("briefing.action.confirm")}</button>
                                </form>
                            @endif
                            @if(member.canDecline())
                                <form method="post" action="${view.url()}/decline">
                                    @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                                    <input type="hidden" name="operative" value="${member.operativeId()}">
                                    <button type="submit" class="btn btn-sm btn-outline-danger w-100"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("briefing.action.decline")}</button>
                                </form>
                            @endif
                            @if(member.canUnregister())
                                <form method="post" action="${view.url()}/unregister">
                                    @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                                    <input type="hidden" name="operative" value="${member.operativeId()}">
                                    <button type="submit" class="btn btn-sm btn-outline-secondary w-100"><i class="bi bi-person-dash me-1" aria-hidden="true"></i>${t.text("briefing.action.unregister")}</button>
                                </form>
                            @endif
                        </div>
                    </div>
                @endfor
            </div>
        @endif

        @if(view.full() && !view.deleted())
            <p class="alert alert-info" role="status" id="briefing-full"><i class="bi bi-info-circle me-1" aria-hidden="true"></i>${t.text("briefing.full")}</p>
        @endif
        @if(!view.addable().isEmpty() || !view.addableOtherFactions().isEmpty())
            <section class="mb-4" aria-labelledby="briefing-add">
                <h2 class="h5" id="briefing-add">${t.text("briefing.add.heading")}</h2>
                <p class="small text-muted">${t.text("briefing.add.hint")}</p>
                <form method="post" action="${view.url()}/add" class="d-flex flex-wrap gap-2 align-items-end">
                    @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                    <%-- A fixed width, so that a searchable picker (ADR-034) does not move the button when it gets or
                         loses the focus. --%>
                    <div class="dcis-picker">
                        <label class="form-label" for="add-operative">${t.text("briefing.add.operative")} @template.dcis.fragments.required(t = t)</label>
                        <select class="form-select" id="add-operative" name="operative" required>
                            @for(var option : view.addable())
                                <option value="${option.value()}">${option.label()}</option>
                            @endfor
                            @for(var group : view.addableOtherFactions())
                                <optgroup label="${group.label()}">
                                    @for(var option : group.options())
                                        <option value="${option.value()}">${option.label()}</option>
                                    @endfor
                                </optgroup>
                            @endfor
                        </select>
                    </div>
                    @if(!view.addableOtherFactions().isEmpty())
                        <div class="form-check small mb-2">
                            <input class="form-check-input" type="checkbox" name="acknowledged" value="true" id="add-acknowledged">
                            <label class="form-check-label" for="add-acknowledged">${t.text("briefing.add.acknowledge")}</label>
                        </div>
                    @endif
                    <button type="submit" class="btn btn-primary"><i class="bi bi-person-plus me-1" aria-hidden="true"></i>${t.text("briefing.action.add")}</button>
                </form>
            </section>
        @endif

        @if(!view.myOperatives().isEmpty())
            <section aria-labelledby="briefing-register">
                <h2 class="h5" id="briefing-register">${t.text("briefing.register.heading")}</h2>
                <p class="small text-muted">${t.text("briefing.register.hint")}</p>
                <form method="post" action="${view.url()}/register" class="d-flex flex-wrap gap-2 align-items-end">
                    @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                    <div class="dcis-picker">
                        <label class="form-label" for="register-operative">${t.text("briefing.register.operative")} @template.dcis.fragments.required(t = t)</label>
                        <select class="form-select" id="register-operative" name="operative" required>
                            @for(var option : view.myOperatives())
                                <option value="${option.value()}">${option.label()}</option>
                            @endfor
                        </select>
                    </div>
                    <button type="submit" class="btn btn-primary"><i class="bi bi-person-plus me-1" aria-hidden="true"></i>${t.text("briefing.action.register")}</button>
                </form>
            </section>
        @endif
    </div>
    <div class="tab-pane fade" id="dcis-pane-history" role="tabpanel" aria-labelledby="dcis-tab-history" tabindex="0">
        <div id="dcis-history-slot" aria-live="polite"></div>
    </div>
    </div>

    @if(view.canEdit() && !view.deleted())
        @template.dcis.fragments.confirmModal(modalId = "dcis-delete-modal", action = view.url() + "/delete", csrf = csrf,
            title = t.text("briefing.confirm.delete.title"), text = t.text("briefing.confirm.delete.text"),
            confirm = t.text("action.delete"), icon = "trash", cancel = t.text("action.cancel"), danger = true)
    @endif
`)
