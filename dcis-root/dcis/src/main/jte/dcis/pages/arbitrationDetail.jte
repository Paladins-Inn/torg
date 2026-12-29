<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The detail page of an arbitration (ADR-060): subject, parties, claim, judgment, preceding judge, the
     arbitration-blocklist, and the history. The view model carries only the actions that the user may take. --%>
@param de.paladinsinn.torg.dcis.web.model.ArbitrationDetailView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
!{var actions = view.actions();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = view.name(), content = @`
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-bank me-2" aria-hidden="true"></i>${view.name()}</h1>
        <span class="badge ${view.statusCss()}" id="arb-status">${view.status()}</span>
        <span class="dcis-id"><span class="text-muted">${t.text("arbitration.id")}</span> <code>${view.id()}</code></span>
    </div>
    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links())

    <ul class="nav nav-tabs mb-4" id="dcis-detail-tabs" role="tablist">
        <li class="nav-item" role="presentation">
            <button class="nav-link active" id="dcis-tab-details" data-bs-toggle="tab" data-bs-target="#dcis-pane-details"
                    type="button" role="tab" aria-controls="dcis-pane-details" aria-selected="true">${t.text("detail.tab.details")}</button>
        </li>
        <li class="nav-item" role="presentation">
            <button class="nav-link" id="dcis-tab-history" data-bs-toggle="tab" data-bs-target="#dcis-pane-history"
                    type="button" role="tab" aria-controls="dcis-pane-history" aria-selected="false"
                    hx-get="${actions.historyUrl()}" hx-trigger="shown.bs.tab once" hx-target="#dcis-history-slot"
                    hx-swap="innerHTML">${t.text("detail.tab.history")}</button>
        </li>
    </ul>

    <div class="tab-content">
    <div class="tab-pane fade show active" id="dcis-pane-details" role="tabpanel" aria-labelledby="dcis-tab-details" tabindex="0">
        <dl class="row dcis-facts">
            <dt class="col-sm-3">${t.text("arbitration.subject")}</dt>
            <dd class="col-sm-9">
                @if(view.subjectUrl() != null)
                    <a href="${view.subjectUrl()}">${view.subject()}</a>
                @else
                    ${view.subject()}
                @endif
            </dd>
            <dt class="col-sm-3">${t.text("arbitration.startedBy")}</dt><dd class="col-sm-9">${view.startedBy()}</dd>
            <dt class="col-sm-3">${t.text("arbitration.judge")}</dt>
            <dd class="col-sm-9 d-flex flex-wrap align-items-center gap-2">
                <span id="arb-judge">${view.judge()}</span>
                @if(actions.challengeUrl() != null)
                    <a class="btn btn-sm btn-outline-warning" href="${actions.challengeUrl()}" aria-describedby="arb-judge"
                       data-dcis-arbitration-start="judge"><i class="bi bi-bank me-1" aria-hidden="true"></i>${t.text("arbitration.action.start.judge")}</a>
                @endif
            </dd>
            <dt class="col-sm-3">${t.text("arbitration.created")}</dt><dd class="col-sm-9">${view.created()}</dd>
            <dt class="col-sm-3">${t.text("arbitration.modified")}</dt><dd class="col-sm-9">${view.modified()}</dd>
            @if(view.isDeleted())
                <dt class="col-sm-3">${t.text("arbitration.deleted")}</dt><dd class="col-sm-9">${view.deleted()}</dd>
            @endif
        </dl>

        <section class="mb-4" aria-labelledby="arb-claim">
            <h2 class="h5" id="arb-claim">${t.text("arbitration.claim")}</h2>
            <div class="card"><div class="card-body dcis-text">${view.claim()}</div></div>
        </section>

        @if(view.isConcluded())
            <section class="mb-4" aria-labelledby="arb-judgment">
                <h2 class="h5" id="arb-judgment">${t.text("arbitration.judgment")}</h2>
                <div class="card border-success"><div class="card-body dcis-text" id="arb-judgment-text">${view.judgment()}</div></div>
            </section>
        @endif

        <section class="mb-4" aria-labelledby="arb-parties">
            <h2 class="h5" id="arb-parties">${t.text("arbitration.parties")}</h2>
            @if(view.parties().isEmpty())
                <p class="text-muted">${t.text("arbitration.parties.empty")}</p>
            @else
                <div class="table-responsive">
                    <table class="table table-sm align-middle dcis-stack">
                        <caption class="visually-hidden">${t.text("arbitration.parties")}</caption>
                        <thead>
                        <tr>
                            <th scope="col">${t.text("arbitration.party.name")}</th>
                            <th scope="col">${t.text("arbitration.party.role")}</th>
                        </tr>
                        </thead>
                        <tbody>
                        @for(var party : view.parties())
                            <tr>
                                <td data-label="${t.text("arbitration.party.name")}">${party.name()}</td>
                                <td data-label="${t.text("arbitration.party.role")}">${party.role()}</td>
                            </tr>
                        @endfor
                        </tbody>
                    </table>
                </div>
            @endif
        </section>

        <section class="mb-4" aria-labelledby="arb-blocklist">
            <h2 class="h5" id="arb-blocklist">${t.text("arbitration.blocklist")}</h2>
            <p class="small text-muted">${t.text("arbitration.blocklist.hint")}</p>
            @if(view.blocklist().isEmpty())
                <p class="text-muted">${t.text("arbitration.blocklist.empty")}</p>
            @else
                <ul class="list-group mb-3">
                    @for(var block : view.blocklist())
                        <li class="list-group-item d-flex flex-wrap align-items-center gap-2">
                            <span class="me-auto">${t.text("arbitration.blocklist.pair", block.firstName(), block.secondName())}</span>
                            @if(block.startUrl() != null)
                                <a class="btn btn-sm btn-outline-warning" href="${block.startUrl()}" data-dcis-arbitration-start="blocklist-entry"
                                   aria-label="${t.text("arbitration.action.start.block.label", block.firstName(), block.secondName())}"><i class="bi bi-bank me-1" aria-hidden="true"></i>${t.text("arbitration.action.start.block")}</a>
                            @endif
                            @if(block.removable() && actions.unblockUrl() != null)
                                <form method="post" action="${actions.unblockUrl()}" class="d-inline">
                                    @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                                    <input type="hidden" name="first" value="${block.first()}">
                                    <input type="hidden" name="second" value="${block.second()}">
                                    <button type="submit" class="btn btn-sm btn-outline-danger"
                                            aria-label="${t.text("arbitration.blocklist.remove.label", block.firstName(), block.secondName())}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("arbitration.blocklist.remove")}</button>
                                </form>
                            @endif
                        </li>
                    @endfor
                </ul>
            @endif
            @if(actions.blockUrl() != null && view.partyOptions().size() > 1)
                <form method="post" action="${actions.blockUrl()}" class="row g-2 align-items-end" id="arb-block-form">
                    @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                    <div class="col-sm-4">
                        <label class="form-label" for="arb-block-first">${t.text("arbitration.blocklist.first")} @template.dcis.fragments.required(t = t)</label>
                        <select class="form-select" id="arb-block-first" name="first" required>
                            @for(var option : view.partyOptions())
                                <option value="${option.value()}">${option.label()}</option>
                            @endfor
                        </select>
                    </div>
                    <div class="col-sm-4">
                        <label class="form-label" for="arb-block-second">${t.text("arbitration.blocklist.second")} @template.dcis.fragments.required(t = t)</label>
                        <select class="form-select${fieldErrors.css("arb-block-second")}" id="arb-block-second" name="second" required
                                aria-invalid="${fieldErrors.invalid("arb-block-second")}" aria-describedby="${fieldErrors.describedBy("arb-block-second", null)}">
                            @for(var option : view.partyOptions())
                                <option value="${option.value()}">${option.label()}</option>
                            @endfor
                        </select>
                        @template.dcis.fragments.fieldError(errors = fieldErrors, id = "arb-block-second")
                    </div>
                    <div class="col-sm-auto">
                        <button type="submit" class="btn btn-outline-primary"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${t.text("arbitration.blocklist.add")}</button>
                    </div>
                </form>
            @endif
        </section>

        @if(actions.judgeUrl() != null)
            <section class="card mb-4" aria-labelledby="arb-assign">
                <div class="card-body">
                    <h2 class="h5 card-title" id="arb-assign">${t.text("arbitration.assign.heading")}</h2>
                    @if(view.judgeOptions().isEmpty())
                        <p class="text-muted mb-0">${t.text("arbitration.assign.empty")}</p>
                    @else
                        <form method="post" action="${actions.judgeUrl()}" class="row g-2 align-items-end">
                            @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                            <input type="hidden" name="shownJudge" value="${view.shownJudge()}">
                            <div class="col-sm-6">
                                <label class="form-label" for="arb-judge-select">${t.text("arbitration.judge")} @template.dcis.fragments.required(t = t)</label>
                                <select class="form-select${fieldErrors.css("arb-judge-select")}" id="arb-judge-select" name="judge" required
                                        aria-invalid="${fieldErrors.invalid("arb-judge-select")}" aria-describedby="${fieldErrors.describedBy("arb-judge-select", "arb-assign-hint")}">
                                    @for(var option : view.judgeOptions())
                                        <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                                    @endfor
                                </select>
                                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "arb-judge-select")
                                <div class="form-text" id="arb-assign-hint">${t.text("arbitration.assign.hint")}</div>
                            </div>
                            <div class="col-sm-auto">
                                <button type="submit" class="btn btn-outline-primary"><i class="bi bi-person-check me-1" aria-hidden="true"></i>${t.text("arbitration.assign.submit")}</button>
                            </div>
                        </form>
                    @endif
                </div>
            </section>
        @endif

        @if(actions.concludeUrl() != null)
            <section class="card mb-4" aria-labelledby="arb-conclude">
                <div class="card-body">
                    <h2 class="h5 card-title" id="arb-conclude">${view.isConcluded() ? t.text("arbitration.conclude.replace") : t.text("arbitration.conclude.heading")}</h2>
                    <form method="post" action="${actions.concludeUrl()}" novalidate id="arb-conclude-form">
                        @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                        <input type="hidden" name="shownClaim" value="${view.shown().claim()}">
                        <input type="hidden" name="shownJudgment" value="${view.shown().judgment()}">
                        @for(var party : view.shown().parties())<input type="hidden" name="shownParties" value="${party.toString()}">@endfor
                        <div class="mb-3">
                            <label class="form-label" for="arb-judgment-input">${t.text("arbitration.judgment")} @template.dcis.fragments.required(t = t)</label>
                            <textarea class="form-control${view.judgmentInvalid() ? " is-invalid" : ""}" id="arb-judgment-input" name="judgment" rows="5"
                                      maxlength="5000" required aria-describedby="${fieldErrors.describedBy("arb-judgment-input", "arb-judgment-hint")}"
                                      aria-invalid="${view.judgmentInvalid() ? "true" : "false"}">${view.judgmentInput()}</textarea>
                            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "arb-judgment-input")
                            <div class="form-text" id="arb-judgment-hint">${t.text("arbitration.conclude.hint")}</div>
                        </div>
                        <div class="mb-3">
                            <label class="form-label" for="arb-conclude-history">${t.text("form.history-entry")}</label>
                            <input class="form-control" id="arb-conclude-history" name="historyEntry" type="text" maxlength="5000">
                        </div>
                        <button type="submit" class="btn btn-success"><i class="bi bi-check2-square me-1" aria-hidden="true"></i>${t.text("arbitration.conclude.submit")}</button>
                    </form>
                </div>
            </section>
        @endif

        @if(actions.editUrl() != null || actions.deleteUrl() != null || actions.restoreUrl() != null)
            <div class="d-flex flex-wrap gap-2 mb-4">
                @if(actions.editUrl() != null)
                    <a class="btn btn-primary" href="${actions.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("action.edit")}</a>
                @endif
                @if(actions.deleteUrl() != null)
                    <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#dcis-delete-modal">
                        <i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("action.delete")}
                    </button>
                @endif
                @if(actions.restoreUrl() != null)
                    <form method="post" action="${actions.restoreUrl()}">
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
    @if(actions.deleteUrl() != null)
        @template.dcis.fragments.confirmModal(modalId = "dcis-delete-modal", action = actions.deleteUrl(), csrf = csrf,
            title = t.text("arbitration.confirm.delete.title"), text = t.text("arbitration.confirm.delete.text"),
            confirm = t.text("action.delete"), icon = "trash", cancel = t.text("action.cancel"), danger = true)
    @endif
`)
