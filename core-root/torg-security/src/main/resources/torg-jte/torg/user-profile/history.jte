<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The history tab of a user profile (ADR-053, ADR-064), loaded by HTMX: the entries that the viewer reads, the newest
     first, without secrets, and the form of a manual entry for the viewers who add them.

     view   the history.
     t      the texts.
     fieldErrors  the errors of a refused form at their fields (A11Y-16). --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.HistoryView view
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t
@param de.paladinsinn.torg.core.security.web.UserProfileFieldErrors fieldErrors = de.paladinsinn.torg.core.security.web.UserProfileFieldErrors.none()

<div id="torg-up-history">
    @template.torg.user-profile.errors(errors = view.errors(), t = t, links = fieldErrors.links())
    @if(view.rows().isEmpty())
        <p class="text-body-secondary">${t.text("user-profile.history.empty")}</p>
    @else
        <div class="table-responsive">
            <table class="table table-sm align-middle">
                <caption class="visually-hidden">${t.text("user-profile.tab.history")}</caption>
                <thead>
                <tr>
                    <th scope="col">${t.text("user-profile.history.created")}</th>
                    <th scope="col">${t.text("user-profile.history.type")}</th>
                    <th scope="col">${t.text("user-profile.history.data")}</th>
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr>
                        <td class="text-nowrap">${row.created()}</td>
                        <td>${row.type()}
                            @if(row.byOther())
                                <span class="badge text-bg-light border ms-1">${t.text("user-profile.history.by-other")}</span>
                            @endif
                            @if(row.visibility() != null)
                                <span class="badge text-bg-secondary ms-1">${row.visibility()}</span>
                            @endif
                        </td>
                        <td>${row.data()}</td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif
    @template.torg.user-profile.pager(paging = view.paging(), hxTarget = "#torg-up-history", t = t)
    @if(view.form() != null)
        <form method="post" action="${view.form().action()}" hx-post="${view.form().action()}" hx-target="#torg-up-history"
              hx-swap="outerHTML" class="mt-3" aria-labelledby="torg-up-history-form-heading">
            <h2 class="h6" id="torg-up-history-form-heading">${t.text("user-profile.history.add.heading")}</h2>
            @if(view.form().csrf() != null)
                <input type="hidden" name="${view.form().csrf().parameterName()}" value="${view.form().csrf().token()}">
            @endif
            <div class="row g-2 align-items-end">
                <div class="col-sm-3">
                    <label class="form-label" for="torg-up-history-visibility">${t.text("user-profile.history.visibility")}</label>
                    <select class="form-select${fieldErrors.text("torg-up-history-visibility") != null ? " is-invalid" : ""}" id="torg-up-history-visibility" name="visibility"
                            aria-invalid="${fieldErrors.text("torg-up-history-visibility") != null ? "true" : null}"
                            aria-describedby="${fieldErrors.describedBy("torg-up-history-visibility", null)}">
                        @for(var option : view.form().visibilities())
                            <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                        @endfor
                    </select>
                    @template.torg.user-profile.fieldError(errors = fieldErrors, id = "torg-up-history-visibility")
                </div>
                <div class="col-sm-7">
                    <label class="form-label" for="torg-up-history-data">${t.text("user-profile.history.data")}</label>
                    <input class="form-control${fieldErrors.text("torg-up-history-data") != null ? " is-invalid" : ""}" id="torg-up-history-data" name="data" type="text" required
                           maxlength="${view.form().maxLength()}" autocomplete="off"
                           aria-invalid="${fieldErrors.text("torg-up-history-data") != null ? "true" : null}"
                           aria-describedby="${fieldErrors.describedBy("torg-up-history-data", null)}">
                    @template.torg.user-profile.fieldError(errors = fieldErrors, id = "torg-up-history-data")
                </div>
                <div class="col-sm-2">
                    <button type="submit" class="btn btn-primary w-100"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${t.text("user-profile.history.add")}</button>
                </div>
            </div>
        </form>
    @endif
</div>
