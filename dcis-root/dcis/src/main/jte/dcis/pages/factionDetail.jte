<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.FactionDetailView view
@param de.paladinsinn.torg.dcis.web.model.FactionImagesView images = null
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), failed = view.xp() != null && !view.xp().errors().isEmpty(), title = view.name(), content = @`
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-flag me-2" aria-hidden="true"></i>${t.text("factions.detail.heading")}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("factions.id")}</span> <code>${view.id()}</code></span>
    </div>

    <ul class="nav nav-tabs mb-4" id="dcis-detail-tabs" role="tablist">
        <li class="nav-item" role="presentation">
            <button class="nav-link active" id="dcis-tab-details" data-bs-toggle="tab" data-bs-target="#dcis-pane-details"
                    type="button" role="tab" aria-controls="dcis-pane-details" aria-selected="true">${t.text("detail.tab.details")}</button>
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
        <dl class="row dcis-facts">
            <dt class="col-sm-3">${t.text("factions.slug")}</dt><dd class="col-sm-9"><code>${view.slug()}</code></dd>
            <dt class="col-sm-3">${t.text("factions.name")}</dt><dd class="col-sm-9">${view.name()}</dd>
            <dt class="col-sm-3">${t.text("factions.cosm")}</dt><dd class="col-sm-9">@template.dcis.fragments.cosmBadge(cosm = view.cosm())</dd>
            <dt class="col-sm-3">${t.text("factions.cosm-id")}</dt><dd class="col-sm-9"><code>${view.cosmId()}</code></dd>
            @if(view.systemName() != null)
                <dt class="col-sm-3">${t.text("factions.system-name")}</dt><dd class="col-sm-9">${view.systemName()}</dd>
            @endif
            <dt class="col-sm-3">${t.text("factions.created")}</dt><dd class="col-sm-9">${view.created() == null || view.created().isEmpty() ? t.text("operative.none") : view.created()}</dd>
            <dt class="col-sm-3">${t.text("factions.modified")}</dt><dd class="col-sm-9">${view.modified() == null || view.modified().isEmpty() ? t.text("operative.none") : view.modified()}</dd>
            @if(view.xp() != null)
                <dt class="col-sm-3">${t.text("factions.xp")}</dt><dd class="col-sm-9" id="dcis-faction-xp">${view.xp().balance()}</dd>
            @endif
        </dl>
        @if(view.xp() != null && view.xp().canChange())
            <%-- JUDGE, ORGA, and ADMIN set the XP balance directly (ADR-062); the change writes a history entry. --%>
            <section class="mb-4" aria-labelledby="dcis-faction-xp-change">
                <h2 class="h6" id="dcis-faction-xp-change">${t.text("factions.xp.change")}</h2>
                @template.dcis.fragments.errors(errors = view.xp().errors(), t = t, fields = fieldErrors.links())
                <form method="post" action="${view.xp().action()}" class="row g-2 align-items-end" novalidate>
                    @if(view.frame().csrf() != null)<input type="hidden" name="${view.frame().csrf().parameterName()}" value="${view.frame().csrf().token()}">@endif
                    @if(view.xp().version() != null)<input type="hidden" name="version" value="${view.xp().version()}">@endif
                    <div class="col-12 col-md-3">
                        <label class="form-label" for="f-xp-balance">${t.text("factions.xp.balance")} @template.dcis.fragments.required(t = t)</label>
                        <input class="form-control${fieldErrors.css("f-xp-balance")}" id="f-xp-balance" name="balance" type="number" min="0" max="10000000" step="1"
                               inputmode="numeric" value="${view.xp().value()}" required
                               aria-invalid="${fieldErrors.invalid("f-xp-balance")}" aria-describedby="${fieldErrors.describedBy("f-xp-balance", null)}">
                        @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-xp-balance")
                    </div>
                    <div class="col-12 col-md-6">
                        <label class="form-label" for="f-xp-history">${t.text("form.history-entry")}</label>
                        <input class="form-control${fieldErrors.css("f-xp-history")}" id="f-xp-history" name="historyEntry" type="text" maxlength="5000"
                               aria-invalid="${fieldErrors.invalid("f-xp-history")}" aria-describedby="${fieldErrors.describedBy("f-xp-history", null)}">
                        @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-xp-history")
                    </div>
                    <div class="col-12 col-md-3">
                        <button type="submit" class="btn btn-outline-primary w-100"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("factions.xp.save")}</button>
                    </div>
                </form>
            </section>
        @endif
        @if(view.canEdit())
            <div class="d-flex flex-wrap gap-2 mb-4">
                <a class="btn btn-primary" href="${view.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("action.edit")}</a>
                <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal" data-bs-target="#dcis-delete-modal">
                    <i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("factions.action.delete")}
                </button>
            </div>
        @endif

        @if(images != null && (!images.images().isEmpty() || images.canEdit()))
            <%-- The images of the faction (ADR-042): copies in the image function; a source URL is text, never a link. --%>
            <section class="mb-4" aria-labelledby="detail-images">
                <h2 class="h5" id="detail-images">${t.text("factions.images.heading")}</h2>
                @if(images.images().isEmpty())
                    <p class="text-muted">${t.text("factions.images.none")}</p>
                @else
                    <div class="row g-3 dcis-faction-images">
                        @for(var image : images.images())
                            <figure class="col-12 col-sm-6 col-lg-4 mb-0">
                                <div class="card h-100"><div class="card-body">
                                    <%-- Only the symbol image shows its focal point or frame; a logo and a favicon stay whole. --%>
                                    !{var rendition = image.image() == null ? null : image.image().rendition(de.paladinsinn.torg.dcis.web.model.ImageUse.SYMBOL.aspect());}
                                    @if(rendition != null)
                                        @template.torg.images.framedImage(rendition = rendition, src = image.src(), alt = image.alt(), boxClass = "dcis-faction-symbol")
                                    @else
                                        <img class="img-fluid dcis-faction-image" src="${image.src()}" alt="${image.alt()}">
                                    @endif
                                    <figcaption class="mt-2">
                                        <strong>${image.legend()}</strong>
                                        @if(!image.alt().isEmpty())<br><span class="text-muted">${image.alt()}</span>@endif
                                        @if(image.sourceUrl() != null)
                                            <br><small class="text-muted text-break">${t.text("factions.images.source")} <code>${image.sourceUrl()}</code></small>
                                        @endif
                                    </figcaption>
                                </div></div>
                            </figure>
                        @endfor
                    </div>
                @endif
                @if(images.canEdit())
                    <a class="btn btn-outline-primary mt-3" href="${images.editUrl()}"><i class="bi bi-image me-1" aria-hidden="true"></i>${t.text("factions.images.action")}</a>
                @endif
            </section>
        @endif

        <section class="mb-4" aria-labelledby="detail-description">
            <h2 class="h5" id="detail-description">${t.text("factions.description")}</h2>
            <div class="card"><div class="card-body dcis-text">${view.description() == null ? "" : view.description()}</div></div>
        </section>
    </div>
    <div class="tab-pane fade" id="dcis-pane-history" role="tabpanel" aria-labelledby="dcis-tab-history" tabindex="0">
        <div id="dcis-history-slot" aria-live="polite"></div>
    </div>
    </div>

    @if(view.canEdit())
        @template.dcis.fragments.confirmModal(modalId = "dcis-delete-modal", action = view.deleteUrl(), csrf = view.frame().csrf(),
            title = t.text("factions.confirm.delete.title"), text = t.text("factions.confirm.delete.text"),
            confirm = t.text("factions.action.delete"), cancel = t.text("action.cancel"), danger = true)
    @endif
`)
