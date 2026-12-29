<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.ReportDetailView view
<%-- The button "Request arbitration" (ADR-060), from ArbitrationStartAdvice: the start form for a user who may challenge
     the report; else null. --%>
@param String arbitrationStartUrl = null

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
!{boolean teamTab = "team".equals(view.activeTab());}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = view.name(), content = @`
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-file-earmark-text me-2" aria-hidden="true"></i>${t.text("reports.detail.heading")}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("reports.id")}</span> <code>${view.id()}</code></span>
    </div>

    <ul class="nav nav-tabs mb-4" id="dcis-detail-tabs" role="tablist">
        <li class="nav-item" role="presentation">
            <button class="nav-link ${teamTab ? "" : "active"}" id="dcis-tab-details" data-bs-toggle="tab" data-bs-target="#dcis-pane-details"
                    type="button" role="tab" aria-controls="dcis-pane-details" aria-selected="${!teamTab}">${t.text("detail.tab.details")}</button>
        </li>
        <li class="nav-item" role="presentation">
            <button class="nav-link ${teamTab ? "active" : ""}" id="dcis-tab-team" data-bs-toggle="tab" data-bs-target="#dcis-pane-team"
                    type="button" role="tab" aria-controls="dcis-pane-team" aria-selected="${teamTab}">${t.text("reports.tab.team")}</button>
        </li>
        <li class="nav-item" role="presentation">
            <button class="nav-link" id="dcis-tab-history" data-bs-toggle="tab" data-bs-target="#dcis-pane-history"
                    type="button" role="tab" aria-controls="dcis-pane-history" aria-selected="false"
                    hx-get="${view.historyUrl()}" hx-trigger="shown.bs.tab once" hx-target="#dcis-history-slot"
                    hx-swap="innerHTML">${t.text("detail.tab.history")}</button>
        </li>
    </ul>

    <div class="tab-content">
    <div class="tab-pane fade ${teamTab ? "" : "show active"}" id="dcis-pane-details" role="tabpanel" aria-labelledby="dcis-tab-details" tabindex="0">
        @template.dcis.fragments.titleImage(image = view.image())
        <div class="row g-4 mb-4">
            <div class="col-12 col-lg-8">
                <dl class="row dcis-facts">
                    @template.dcis.fragments.ced(t = t, ced = view.ced(), mode = "facts", term = "col-sm-4", description = "col-sm-8")
                    <dt class="col-sm-4">${t.text("reports.name")}</dt><dd class="col-sm-8">${view.name()}</dd>
                    <dt class="col-sm-4">${t.text("reports.commander")}</dt><dd class="col-sm-8">
                        @if(view.commanderUrl() != null)
                            <a href="${view.commanderUrl()}">${view.commander()}</a>
                        @else
                            <span class="text-muted">${t.text("reports.commander.hidden")}</span>
                        @endif
                    </dd>
                    <dt class="col-sm-4">${t.text("reports.faction")}</dt><dd class="col-sm-8">${view.faction()}</dd>
                    <dt class="col-sm-4">${t.text("reports.date")}</dt><dd class="col-sm-8 small text-muted">${view.date()}</dd>
                    <dt class="col-sm-4">${t.text("reports.success")}</dt><dd class="col-sm-8"><span class="badge ${view.successClass()}">${view.success()}</span></dd>
                    <dt class="col-sm-4">${t.text("reports.created")}</dt><dd class="col-sm-8">${view.created() == null || view.created().isEmpty() ? t.text("operative.none") : view.created()}</dd>
                    <dt class="col-sm-4">${t.text("reports.modified")}</dt><dd class="col-sm-8">${view.modified() == null || view.modified().isEmpty() ? t.text("operative.none") : view.modified()}</dd>
                    @if(view.deleted() != null)
                        <dt class="col-sm-4">${t.text("reports.deleted")}</dt><dd class="col-sm-8">${view.deleted()}</dd>
                    @endif
                </dl>
                @if(arbitrationStartUrl != null)
                    <div class="d-flex flex-wrap gap-2 mb-2">
                        <a class="btn btn-outline-warning" href="${arbitrationStartUrl}" data-dcis-arbitration-start="report"><i class="bi bi-bank me-1" aria-hidden="true"></i>${t.text("arbitration.action.start.report")}</a>
                    </div>
                @endif
                @if(view.canEdit())
                    <div class="d-flex flex-wrap gap-2">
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
            </div>
            @if(view.note() != null)
                <aside class="col-12 col-lg-4 dcis-note-aside" aria-labelledby="dcis-note-heading">
                    <div class="dcis-related-tile">
                        <h2 class="h6" id="dcis-note-heading">${t.text("reports.note.heading")}</h2>
                        @template.dcis.fragments.noteTile(tile = view.note(), t = t)
                    </div>
                </aside>
            @endif
        </div>
    </div>

    <div class="tab-pane fade ${teamTab ? "show active" : ""}" id="dcis-pane-team" role="tabpanel" aria-labelledby="dcis-tab-team" tabindex="0">
        @template.dcis.fragments.errors(errors = view.errors(), t = t, heading = "")

        @if(!view.registerable().isEmpty())
            <form method="post" action="${view.teamUrl()}" class="row g-2 align-items-end mb-4">
                @if(csrf != null)
                    <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                @endif
                <div class="col-12 col-md-6">
                    <label class="form-label" for="register-operative">${t.text("reports.team.register.label")} @template.dcis.fragments.required(t = t)</label>
                    <select class="form-select" id="register-operative" name="operative" required>
                        @for(var option : view.registerable())
                            <option value="${option.value()}">${option.label()}</option>
                        @endfor
                    </select>
                </div>
                <div class="col-12 col-md-3">
                    <button type="submit" class="btn btn-primary"><i class="bi bi-person-plus me-1" aria-hidden="true"></i>${t.text("reports.team.register")}</button>
                </div>
            </form>
        @endif

        @if(view.team().isEmpty())
            <p class="text-muted">${t.text("reports.team.empty")}</p>
        @else
            <ul class="list-unstyled dcis-team-list">
            @for(var member : view.team())
                <li class="dcis-team-member">
                    @template.dcis.fragments.participantTile(tile = member.tile(), t = t)
                    <div class="dcis-team-actions small">
                        @if(member.canConfirm())
                            @if(member.mismatchNote() != null)
                                <p class="text-warning-emphasis mb-1"><i class="bi bi-exclamation-triangle me-1" aria-hidden="true"></i>${member.mismatchNote()}</p>
                            @endif
                            <form method="post" action="${member.actionUrl()}/confirm" class="mb-1">
                                @if(csrf != null)
                                    <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                @endif
                                @if(member.declined())<input type="hidden" name="shownDeclined" value="true">@endif
                                @if(member.mismatchNote() != null)
                                    <div class="form-check">
                                        <input class="form-check-input" id="ack-${member.id()}" name="factionMismatchAcknowledged" type="checkbox" value="true">
                                        <label class="form-check-label" for="ack-${member.id()}">${t.text("reports.team.acknowledge")}</label>
                                    </div>
                                @endif
                                <button type="submit" class="btn btn-sm btn-success w-100"><i class="bi bi-check2-circle me-1" aria-hidden="true"></i>${t.text("reports.team.confirm")}<span class="visually-hidden"> ${member.tile().name()}</span></button>
                            </form>
                        @endif
                        @if(member.canDecline())
                            <form method="post" action="${member.actionUrl()}/decline" class="mb-1">
                                @if(csrf != null)
                                    <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                @endif
                                <button type="submit" class="btn btn-sm btn-outline-danger w-100"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("reports.team.decline")}<span class="visually-hidden"> ${member.tile().name()}</span></button>
                            </form>
                        @endif
                        @if(member.canUnregister())
                            <form method="post" action="${member.actionUrl()}/unregister" class="mb-1">
                                @if(csrf != null)
                                    <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                                @endif
                                <button type="submit" class="btn btn-sm btn-outline-secondary w-100"><i class="bi bi-person-dash me-1" aria-hidden="true"></i>${t.text("reports.team.unregister")}<span class="visually-hidden"> ${member.tile().name()}</span></button>
                            </form>
                        @endif
                    </div>
                </li>
            @endfor
            </ul>
        @if(view.team().stream().anyMatch(member -> member.canDebrief() || (member.debriefVisible() && member.description() != null)))
        <section class="dcis-team-debriefs mt-4" aria-labelledby="dcis-team-debriefs-heading">
            <h2 class="h6" id="dcis-team-debriefs-heading">${t.text("reports.team.debrief.heading")}</h2>
            @for(var member : view.team())
                @if(member.canDebrief())
                    <form method="post" action="${member.actionUrl()}/debrief" class="dcis-team-debrief mb-4">
                        @if(csrf != null)
                            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                        @endif
                        <h3 class="h6">${member.tile().name()}</h3>
                        <label class="form-label small mb-0" for="debrief-${member.id()}">${t.text("reports.team.debrief.description")} @template.dcis.fragments.required(t = t)</label>
                        <textarea class="form-control mb-2" id="debrief-${member.id()}" name="description" rows="4" maxlength="5000" required>${member.description() == null ? "" : member.description()}</textarea>
                        <div class="row g-2 align-items-end">
                            <div class="col-12 col-md-4">
                                <label class="form-label small mb-0" for="debrief-success-${member.id()}">${t.text("reports.success")}</label>
                                <select class="form-select" id="debrief-success-${member.id()}" name="success">
                                    @for(var option : member.successes())
                                        <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                                    @endfor
                                </select>
                            </div>
                            <div class="col-12 col-md-auto">
                                <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("reports.team.debrief.save")}</button>
                            </div>
                        </div>
                    </form>
                @elseif(member.debriefVisible() && member.description() != null)
                    <div class="dcis-team-debrief mb-4">
                        <h3 class="h6">${member.tile().name()}</h3>
                        <div class="fw-semibold small">${t.text("reports.success")}: ${member.success()}</div>
                        <div class="dcis-text">${member.description()}</div>
                    </div>
                @endif
            @endfor
        </section>
        @endif
        @endif
    </div>

    <div class="tab-pane fade" id="dcis-pane-history" role="tabpanel" aria-labelledby="dcis-tab-history" tabindex="0">
        <div id="dcis-history-slot" aria-live="polite"></div>
    </div>
    </div>

    @if(view.canEdit() && view.deleted() == null)
        @template.dcis.fragments.confirmModal(modalId = "dcis-delete-modal", action = view.deleteUrl(), csrf = csrf,
            title = t.text("reports.confirm.delete.title"), text = t.text("reports.confirm.delete.text"),
            confirm = t.text("action.delete"), icon = "trash", cancel = t.text("action.cancel"), danger = true)
    @endif
`)
