<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The evidences of the consents to the naming of operatives in Core Earth News (ADR-041), for the role ADMIN only. --%>
@param de.paladinsinn.torg.dcis.web.model.NewsConsentEvidenceView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = t.text("news-consent.evidence.heading"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-shield-lock me-2" aria-hidden="true"></i>${t.text("news-consent.evidence.heading")}</h1>
    </div>
    <p>${t.text("news-consent.evidence.hint")}</p>

    <section class="mb-4" aria-labelledby="dcis-news-consent-repetition">
        <h2 class="h5" id="dcis-news-consent-repetition">${t.text("news-consent.repetition.heading")}</h2>
        <p id="dcis-news-consent-repetition-hint">${t.text("news-consent.repetition.hint")}</p>
        <form method="post" action="${view.frame().url(de.paladinsinn.torg.dcis.web.model.Frame.NEWS_CONSENT_EVIDENCE + "/repetition")}">
            @if(csrf != null)
                <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
            @endif
            <input type="hidden" name="returnTo" value="${view.returnTo()}">
            <button type="submit" class="btn btn-outline-secondary" aria-describedby="dcis-news-consent-repetition-hint"><i class="bi bi-arrow-repeat me-1" aria-hidden="true"></i>${t.text("news-consent.repetition.submit")}</button>
        </form>
    </section>

    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links(), heading = t.text("news-consent.evidence.errors"))

    <form method="get" action="${view.frame().url(de.paladinsinn.torg.dcis.web.model.Frame.NEWS_CONSENT_EVIDENCE)}" class="row g-2 align-items-end mb-4" novalidate>
        @for(var field : java.util.List.of("operative", "profile"))
            !{var id = "f-" + field;}
            <div class="col-md-5">
                <label class="form-label" for="${id}">${t.text("news-consent.evidence." + field)}</label>
                <input class="form-control${fieldErrors.css(id)}" type="text" id="${id}" name="${field}" maxlength="36" spellcheck="false"
                       value="${field.equals("operative") ? view.operative() : view.profile()}"
                       aria-invalid="${fieldErrors.invalid(id)}" aria-describedby="${fieldErrors.describedBy(id, null)}">
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = id)
            </div>
        @endfor
        <div class="col-md-auto">
            <button type="submit" class="btn btn-outline-primary"><i class="bi bi-search me-1" aria-hidden="true"></i>${t.text("news-consent.evidence.search")}</button>
        </div>
    </form>

    @if(view.rows().isEmpty())
        <p class="text-body-secondary">${t.text("news-consent.evidence.empty")}</p>
    @endif
    @for(var row : view.rows())
        <article class="card mb-3 dcis-news-consent-evidence" id="evidence-${row.id()}" aria-labelledby="evidence-${row.id()}-title">
            <div class="card-body">
                <h2 class="h6 card-title" id="evidence-${row.id()}-title">${row.name()}, ${row.granted()}</h2>
                <dl class="row dcis-facts mb-2">
                    <dt class="col-sm-4">${t.text("news-consent.evidence.email")}</dt><dd class="col-sm-8 text-break">${row.email() == null ? t.text("operative.none") : row.email()}</dd>
                    <dt class="col-sm-4">${t.text("news-consent.evidence.granted")}</dt><dd class="col-sm-8">${row.granted()}</dd>
                    <dt class="col-sm-4">${t.text("news-consent.evidence.ended")}</dt><dd class="col-sm-8">${row.ended() == null ? t.text("operative.none") : row.ended()}</dd>
                    <dt class="col-sm-4">${t.text("news-consent.evidence.operative")}</dt><dd class="col-sm-8 text-break"><a href="${row.operativeUrl()}">${row.operative()}</a></dd>
                    <dt class="col-sm-4">${t.text("news-consent.evidence.profile")}</dt><dd class="col-sm-8 text-break">@if(row.profileUrl() != null)<a href="${row.profileUrl()}">${row.profile()}</a>@else${row.profile()}@endif</dd>
                    <dt class="col-sm-4">${t.text("news-consent.evidence.delete-after")}</dt><dd class="col-sm-8">${row.deleteAfter() == null ? t.text("news-consent.evidence.with-profile") : row.deleteAfter()}</dd>
                    <dt class="col-sm-4">${t.text("news-consent.evidence.held-since")}</dt><dd class="col-sm-8">${row.heldSince() == null ? t.text("operative.none") : row.heldSince()}</dd>
                </dl>
                <details class="mb-3">
                    <summary>${t.text("news-consent.evidence.declaration", row.declaration(), row.languageName())}</summary>
                    <div class="mt-2" lang="${row.language()}">
                        @for(var paragraph : row.paragraphs())
                            <p>${paragraph}</p>
                        @endfor
                    </div>
                </details>
                <form method="post" action="${row.holdUrl()}">
                    @if(csrf != null)
                        <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
                    @endif
                    <input type="hidden" name="held" value="${row.heldSince() == null ? "true" : "false"}">
                    <input type="hidden" name="returnTo" value="${view.returnTo()}">
                    <button type="submit" class="btn btn-outline-secondary" aria-describedby="evidence-${row.id()}-title"><i class="bi ${row.heldSince() == null ? "bi-lock" : "bi-unlock"} me-1" aria-hidden="true"></i>${t.text(row.heldSince() == null ? "news-consent.evidence.hold" : "news-consent.evidence.release")}</button>
                </form>
            </div>
        </article>
    @endfor
    @template.dcis.fragments.paging(paging = view.paging(), t = t)
`)
