<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The rating of a decision point (ADR-062), for ORGA and ADMIN: XP per faction, 0 to 100000, and the text of the
     history entry. The rating publishes the long text, the world history: the page shows it, and it must not be
     empty; the edit form changes it. A balance never
     becomes negative (decision F45). --%>
@param de.paladinsinn.torg.dcis.web.model.DecisionPointRatingView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = t.text("decision-point.rate.title", view.name()), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-trophy me-2" aria-hidden="true"></i>${t.text("decision-point.rate.title", view.name())}</h1>
    </div>
    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links())
    @if(view.longText() == null)
        <div class="alert alert-warning" role="status" id="dcis-rating-story" tabindex="-1">
            ${t.text("decision-point.rate.long-text-missing")}
            <a href="${view.editUrl()}">${t.text("action.edit")}</a>
        </div>
    @endif
    <p>${view.again() ? t.text("decision-point.rate.again") : t.text("decision-point.rate.first")}</p>

    <form method="post" action="${view.action()}" novalidate>
        @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
        <%-- The rating that the form showed, so a second submit or an unseen rating is refused. --%>
        @for(var entry : view.expectedXp().entrySet())<input type="hidden" name="expectedXp.${entry.getKey()}" value="${entry.getValue()}">@endfor
        <div class="table-responsive mb-3">
            <table class="table table-sm align-middle w-auto">
                <caption class="visually-hidden">${t.text("decision-point.awards")}</caption>
                <thead><tr>
                    <th scope="col">${t.text("decision-point.column.faction")}</th>
                    <th scope="col">${t.text("decision-point.column.xp")}</th>
                    <th scope="col" class="text-end">${t.text("decision-point.column.balance-now")}</th>
                </tr></thead>
                <tbody>
                    @for(var row : view.rows())
                        <tr>
                            <th scope="row"><label for="f-xp-${row.slug()}">${row.faction()} @template.dcis.fragments.required(t = t)</label></th>
                            <td><input class="form-control${fieldErrors.css("f-xp-" + row.slug())}" id="f-xp-${row.slug()}" name="xp.${row.slug()}" type="number"
                                       min="0" max="100000" step="1" inputmode="numeric" value="${row.xp()}" required
                                   aria-invalid="${fieldErrors.invalid("f-xp-" + row.slug())}" aria-describedby="${fieldErrors.describedBy("f-xp-" + row.slug(), null)}">
                            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-xp-" + row.slug())</td>
                            <td class="text-end">${row.balance()}</td>
                        </tr>
                    @endfor
                </tbody>
            </table>
        </div>
        @if(view.longText() != null)
            <%-- The rating publishes this text. The form sends it back, so nobody publishes a text unread. --%>
            <input type="hidden" name="expectedLongText" value="${view.longText()}">
            <section class="mb-3" id="dcis-rating-story" tabindex="-1" aria-labelledby="dcis-rating-story-heading">
                <h2 class="h6" id="dcis-rating-story-heading">${t.text("decision-point.rate.publishes")}</h2>
                <p class="form-text">${t.text("decision-point.rate.publishes.hint")}</p>
                <div class="card"><div class="card-body dcis-text dcis-article">$unsafe{view.longTextHtml()}</div></div>
                @template.dcis.fragments.fieldError(errors = fieldErrors, id = "dcis-rating-story")
            </section>
        @endif
        <div class="mb-3">
            <label class="form-label" for="f-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control${fieldErrors.css("f-history-entry")}" id="f-history-entry" name="historyEntry" type="text" maxlength="5000" value="${view.historyEntry()}"
                   aria-invalid="${fieldErrors.invalid("f-history-entry")}" aria-describedby="${fieldErrors.describedBy("f-history-entry", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-history-entry")
        </div>
        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("decision-point.action.rate")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("action.cancel")}</a>
        </div>
    </form>
`)
