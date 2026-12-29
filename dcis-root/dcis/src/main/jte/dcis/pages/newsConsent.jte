<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The form of the consent to the naming of an operative in Core Earth News (ADR-041): the present declaration in the
     language of the user. The form sends the version and the language that it shows. The checkbox is never selected in
     advance, also not after an error. --%>
@param de.paladinsinn.torg.dcis.web.model.NewsConsentFormView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = t.text("news-consent.form.heading"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-newspaper me-2" aria-hidden="true"></i>${t.text("news-consent.form.heading")}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("operative.id")}</span> <code>${view.id()}</code></span>
    </div>

    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links(), heading = t.text("news-consent.form.errors"))

    <p>${t.text("news-consent.form.hint", view.name())}</p>
    @if(view.renewal())
        <p>${t.text("news-consent.outdated")}</p>
    @endif

    <form method="post" action="${view.action()}" novalidate>
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        <input type="hidden" name="declaration" value="${view.declaration().version()}">
        <input type="hidden" name="language" value="${view.declaration().language()}">
        <section class="card mb-3" aria-labelledby="dcis-declaration-heading">
            <div class="card-body">
                <h2 class="h6" id="dcis-declaration-heading">${t.text("news-consent.declaration", view.declaration().version())}</h2>
                <div id="dcis-declaration" lang="${view.declaration().language()}">
                    @for(var paragraph : view.declaration().paragraphs())
                        <p>${paragraph}</p>
                    @endfor
                </div>
            </div>
        </section>
        <div class="form-check mb-3">
            <input class="form-check-input${fieldErrors.css("f-confirmed")}" type="checkbox" id="f-confirmed" name="confirmed" value="true" required
                   aria-invalid="${fieldErrors.invalid("f-confirmed")}" aria-describedby="${fieldErrors.describedBy("f-confirmed", "dcis-declaration")}">
            <label class="form-check-label" for="f-confirmed">${t.text("news-consent.form.confirm")} @template.dcis.fragments.required(t = t)</label>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-confirmed")
        </div>
        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary" id="dcis-news-consent-submit"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("news-consent.form.submit")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("action.cancel")}</a>
        </div>
    </form>
`)
