<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The narrow page of a report that the reader may not read: it shows what a handler needs to register an operative,
     and nothing of the team, the debriefs, or the note to operatives. --%>
@param de.paladinsinn.torg.dcis.web.model.ReportRegistrationView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = view.name(), content = @`
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-file-earmark-text me-2" aria-hidden="true"></i>${t.text("reports.registration.heading")}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("reports.id")}</span> <code>${view.id()}</code></span>
    </div>

    <dl class="row dcis-facts">
        @template.dcis.fragments.ced(t = t, ced = view.ced(), mode = "facts")
        <dt class="col-sm-3">${t.text("reports.name")}</dt><dd class="col-sm-9">${view.name()}</dd>
        <dt class="col-sm-3">${t.text("reports.faction")}</dt><dd class="col-sm-9">${view.faction()}</dd>
        <dt class="col-sm-3">${t.text("reports.date")}</dt><dd class="col-sm-9 small text-muted">${view.date()}</dd>
        @if(view.commander() != null)
            <dt class="col-sm-3">${t.text("reports.commander")}</dt><dd class="col-sm-9"><a href="${view.commanderUrl()}">${view.commander()}</a></dd>
        @endif
    </dl>

    @template.dcis.fragments.errors(errors = view.errors(), t = t, heading = "")

    <p class="text-muted">${t.text("reports.registration.hint")}</p>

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

    @if(!view.awaiting().isEmpty())
        <h2 class="h6">${t.text("reports.registration.awaiting")}</h2>
        <ul class="list-unstyled" id="dcis-awaiting-consent">
            @for(var option : view.awaiting())
                <li class="mb-3">
                    <span class="fw-semibold">${option.label()}</span>
                    <form method="post" action="${view.teamUrl()}/${option.value()}/confirm" class="mt-1">
                        @if(csrf != null)
                            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                        @endif
                        @if(option.needsAcknowledgement())
                            <div class="form-check small mb-1">
                                <input class="form-check-input" type="checkbox" name="factionMismatchAcknowledged" value="true" id="ack-${option.value()}" required>
                                <label class="form-check-label" for="ack-${option.value()}">${t.text("reports.team.acknowledge")} @template.dcis.fragments.required(t = t)</label>
                            </div>
                        @endif
                        <button type="submit" class="btn btn-sm btn-success"><i class="bi bi-check2-circle me-1" aria-hidden="true"></i>${t.text("reports.team.confirm")}<span class="visually-hidden"> ${option.label()}</span></button>
                    </form>
                    <form method="post" action="${view.teamUrl()}/${option.value()}/decline" class="mt-1">
                        @if(csrf != null)
                            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                        @endif
                        <button type="submit" class="btn btn-sm btn-outline-danger"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("reports.team.decline")}<span class="visually-hidden"> ${option.label()}</span></button>
                    </form>
                </li>
            @endfor
        </ul>
    @endif

    @if(!view.other().isEmpty())
        <h2 class="h6">${t.text("reports.registration.other")}</h2>
        <ul class="list-unstyled">
            @for(var option : view.other())
                <li class="mb-2">
                    <form method="post" action="${view.teamUrl()}/${option.value()}/unregister" class="d-flex align-items-center gap-2">
                        @if(csrf != null)
                            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                        @endif
                        <span>${option.label()}</span>
                        <button type="submit" class="btn btn-sm btn-outline-danger"><i class="bi bi-person-dash me-1" aria-hidden="true"></i>${t.text("reports.team.unregister")}<span class="visually-hidden"> ${option.label()}</span></button>
                    </form>
                </li>
            @endfor
        </ul>
    @endif

    <a class="btn btn-outline-secondary" href="${view.listUrl()}"><i class="bi bi-arrow-left me-1" aria-hidden="true"></i>${t.text("action.back")}</a>
`)
