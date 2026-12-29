<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.DetailView view
@param de.paladinsinn.torg.dcis.web.model.NewsConsentSection newsConsent = null

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), title = view.name(), content = @`
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-person me-2" aria-hidden="true"></i>${t.text("detail.heading")}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("operative.id")}</span> <code>${view.id()}</code></span>
    </div>

    <ul class="nav nav-tabs mb-4" id="dcis-detail-tabs" role="tablist">
        <li class="nav-item" role="presentation">
            <button class="nav-link active" id="dcis-tab-details" data-bs-toggle="tab" data-bs-target="#dcis-pane-details"
                    type="button" role="tab" aria-controls="dcis-pane-details" aria-selected="true">${t.text("detail.tab.details")}</button>
        </li>
        @if(view.frame().signedIn())
            <li class="nav-item" role="presentation">
                <button class="nav-link" id="dcis-tab-briefings" data-bs-toggle="tab" data-bs-target="#dcis-pane-briefings"
                        type="button" role="tab" aria-controls="dcis-pane-briefings" aria-selected="false"
                        hx-get="${view.frame().operativeUrl(view.id())}/briefings" hx-trigger="shown.bs.tab once"
                        hx-target="#dcis-briefings-slot" hx-swap="innerHTML">${t.text("detail.tab.briefings")}</button>
            </li>
        @endif
        <li class="nav-item" role="presentation">
            <button class="nav-link" id="dcis-tab-history" data-bs-toggle="tab" data-bs-target="#dcis-pane-history"
                    type="button" role="tab" aria-controls="dcis-pane-history" aria-selected="false"
                    hx-get="${view.historyUrl()}" hx-trigger="shown.bs.tab once" hx-target="#dcis-history-slot"
                    hx-swap="innerHTML">${t.text("detail.tab.history")}</button>
        </li>
    </ul>

    <div class="tab-content">
    <div class="tab-pane fade show active" id="dcis-pane-details" role="tabpanel" aria-labelledby="dcis-tab-details" tabindex="0">
    <div class="row g-4 mb-4">
        <div class="col-12 col-md-4 col-lg-3">
            @template.dcis.fragments.portrait(image = view.portrait(), alt = t.text("portrait.alt", view.name()),
                use = de.paladinsinn.torg.dcis.web.model.ImageUse.PORTRAIT, cssClass = "dcis-portrait-large")
        </div>
        <div class="col-12 col-md-8 col-lg-9">
            <dl class="row dcis-facts">
                <dt class="col-sm-4">${t.text("operative.name")}</dt><dd class="col-sm-8">${view.name()}</dd>
                @if(view.owner() != null)
                    <dt class="col-sm-4">${t.text("operative.player")}</dt><dd class="col-sm-8">${view.owner()}</dd>
                @endif
                <dt class="col-sm-4">${t.text("operative.cosm")}</dt><dd class="col-sm-8">@template.dcis.fragments.cosmBadge(cosm = view.cosm())</dd>
                <dt class="col-sm-4">${t.text("operative.occupation")}</dt><dd class="col-sm-8">${view.occupation() == null || view.occupation().isBlank() ? t.text("operative.none") : view.occupation()}</dd>
                <dt class="col-sm-4">${t.text("operative.xp")}</dt><dd class="col-sm-8">${view.xp()}</dd>
                <dt class="col-sm-4">${t.text("operative.status")}</dt><dd class="col-sm-8">${view.status()}</dd>
                <dt class="col-sm-4">${t.text("operative.hired")}</dt><dd class="col-sm-8">${view.hired() == null || view.hired().isEmpty() ? t.text("operative.none") : view.hired()}</dd>
                <dt class="col-sm-4">${t.text("operative.modified")}</dt><dd class="col-sm-8">${view.modified() == null || view.modified().isEmpty() ? t.text("operative.none") : view.modified()}</dd>
                <dt class="col-sm-4">${t.text("operative.retired")}</dt><dd class="col-sm-8">${view.retiredAt()}</dd>
            </dl>
            <div class="d-flex flex-wrap gap-2">
                @if(view.canEdit())
                    <a class="btn btn-primary" href="${view.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("action.edit")}</a>
                @endif
                @if(view.canReactivate())
                    <form method="post" action="${view.reactivateUrl()}">
                        @if(csrf != null)
                            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                        @endif
                        <button type="submit" class="btn btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.reactivate")}</button>
                    </form>
                @endif
                @if(view.canAssignOwner())
                    <%-- ORGA, JUDGE, and ADMIN assign every operative to another owner (ADR-041). --%>
                    <a class="btn btn-outline-primary" href="${view.assignOwnerUrl()}"><i class="bi bi-person-plus me-1" aria-hidden="true"></i>${t.text("operative.owner.assign")}</a>
                @endif
                @if(view.canDelete())
                    <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#dcis-pseudonymize-modal">
                        <i class="bi bi-person-x me-1" aria-hidden="true"></i>${t.text("action.pseudonymize")}
                    </button>
                @endif
            </div>
        </div>
    </div>

    <section class="mb-4" aria-labelledby="detail-description">
        <h2 class="h5" id="detail-description">${t.text("operative.description")}</h2>
        <div class="card"><div class="card-body dcis-text">${view.description() == null ? "" : view.description()}</div></div>
    </section>

    @if(newsConsent != null)
        <%-- The consent to the naming in Core Earth News (ADR-041), for those who see the owner. --%>
        <section class="mb-4" id="dcis-news-consent" aria-labelledby="detail-news-consent">
            <h2 class="h5" id="detail-news-consent">${t.text("news-consent.heading")}</h2>
            <p class="mb-2">
                @if(newsConsent.granted())
                    <i class="bi bi-check-circle me-1" aria-hidden="true"></i>${t.text("news-consent.granted", newsConsent.since(), newsConsent.declaration())}
                @else
                    <i class="bi bi-slash-circle me-1" aria-hidden="true"></i>${t.text("news-consent.missing")}
                @endif
            </p>
            @if(newsConsent.granted() && newsConsent.grantUrl() != null)
                <p class="mb-2">${t.text("news-consent.outdated")}</p>
            @endif
            <div class="d-flex flex-wrap gap-2">
                @if(newsConsent.grantUrl() != null)
                    <a class="btn btn-outline-primary" id="dcis-news-consent-grant" href="${newsConsent.grantUrl()}"><i class="bi bi-newspaper me-1" aria-hidden="true"></i>${t.text(newsConsent.granted() ? "news-consent.action.renew" : "news-consent.action.grant")}</a>
                @endif
                @if(newsConsent.withdrawUrl() != null)
                    <a class="btn btn-outline-danger" id="dcis-news-consent-withdraw" href="${newsConsent.withdrawUrl()}"><i class="bi bi-x-circle me-1" aria-hidden="true"></i>${t.text("news-consent.action.withdraw")}</a>
                @endif
                @if(newsConsent.evidenceUrl() != null)
                    <a class="btn btn-outline-secondary" id="dcis-news-consent-evidence" href="${newsConsent.evidenceUrl()}"><i class="bi bi-shield-lock me-1" aria-hidden="true"></i>${t.text("news-consent.evidence.heading")}</a>
                @endif
            </div>
        </section>
    @endif

    @if(view.notes() != null)
        <section class="mb-4" aria-labelledby="detail-notes">
            <h2 class="h5" id="detail-notes">${t.text("operative.notes")}</h2>
            <p class="small text-muted">${t.text("operative.notes.hint")}</p>
            <div class="card"><div class="card-body dcis-text">${view.notes()}</div></div>
        </section>
    @endif
    </div>
    @if(view.frame().signedIn())
        <div class="tab-pane fade" id="dcis-pane-briefings" role="tabpanel" aria-labelledby="dcis-tab-briefings" tabindex="0">
            <div id="dcis-briefings-slot" aria-live="polite"></div>
        </div>
    @endif
    <div class="tab-pane fade" id="dcis-pane-history" role="tabpanel" aria-labelledby="dcis-tab-history" tabindex="0">
        <div id="dcis-history-slot" aria-live="polite"></div>
    </div>
    </div>
    @if(view.canDelete())
        @template.dcis.fragments.confirmModal(modalId = "dcis-pseudonymize-modal", action = view.deleteUrl(), csrf = csrf,
            title = t.text("confirm.pseudonymize.title"), text = t.text("confirm.pseudonymize.text"),
            confirm = t.text("action.pseudonymize"), icon = "person-x", cancel = t.text("action.cancel"), danger = true)
    @endif
`)
