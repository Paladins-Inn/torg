<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The confirmation of the withdrawal of a consent to the naming in Core Earth News (ADR-041). An admin who is not the
     handler confirms that the handler requested it. --%>
@param de.paladinsinn.torg.dcis.web.model.NewsConsentWithdrawalView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = t.text("news-consent.withdrawal.heading"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-x-circle me-2" aria-hidden="true"></i>${t.text("news-consent.withdrawal.heading")}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("operative.id")}</span> <code>${view.id()}</code></span>
    </div>

    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links(), heading = t.text("news-consent.withdrawal.errors"))

    <p>${t.text("news-consent.withdrawal.text", view.name())}</p>
    <p>${t.text("news-consent.withdrawal.released")}</p>

    <form method="post" action="${view.action()}" novalidate>
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        @if(view.onRequest())
            <div class="form-check mb-3">
                <input class="form-check-input${fieldErrors.css("f-requested")}" type="checkbox" id="f-requested" name="requested" value="true" required
                       aria-invalid="${fieldErrors.invalid("f-requested")}" aria-describedby="${fieldErrors.describedBy("f-requested", null)}">
                <label class="form-check-label" for="f-requested">${t.text("news-consent.withdrawal.requested")} @template.dcis.fragments.required(t = t)</label>
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-requested")
            </div>
        @endif
        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-danger" id="dcis-news-consent-withdraw-submit"><i class="bi bi-x-circle me-1" aria-hidden="true"></i>${t.text("news-consent.action.withdraw")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("action.cancel")}</a>
        </div>
    </form>
`)
