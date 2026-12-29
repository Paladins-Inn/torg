<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The form of the blacklist of a user profile (ADR-056, ADR-064); the shared profile pages of torg-security edit the
     other data of the profile. --%>
@param de.paladinsinn.torg.dcis.web.model.ProfileBlacklistFormView view
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = de.paladinsinn.torg.dcis.web.model.FormErrors.none()

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
!{var heading = t.text("userProfiles.blacklist.form.heading", view.name());}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = heading, content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-slash-circle me-2" aria-hidden="true"></i>${heading}</h1>
        <span class="dcis-id"><span class="text-muted">${t.text("userProfiles.id")}</span> <code>${view.id()}</code></span>
    </div>

    @template.dcis.fragments.errors(errors = view.errors(), t = t, fields = fieldErrors.links(), heading = t.text("userProfiles.form.errors"))

    <form method="post" action="${view.action()}" novalidate>
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        @for(var shown : view.shown())<input type="hidden" name="shownBlacklist" value="${shown.toString()}">@endfor
        <div class="mb-3">
            <label class="form-label" for="dcis-blacklist">${t.text("userProfiles.blacklist")}</label>
            <select class="form-select${fieldErrors.css("dcis-blacklist")}" id="dcis-blacklist" name="blacklist" multiple size="8"
                    aria-invalid="${fieldErrors.invalid("dcis-blacklist")}" aria-describedby="${fieldErrors.describedBy("dcis-blacklist", "dcis-blacklist-hint")}">
                @for(var option : view.candidates())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "dcis-blacklist")
            <div class="form-text" id="dcis-blacklist-hint">${t.text("userProfiles.blacklist.hint")}</div>
        </div>
        <div class="mb-3">
            <label class="form-label" for="dcis-blacklist-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control${fieldErrors.css("dcis-blacklist-history-entry")}" id="dcis-blacklist-history-entry" name="historyEntry" type="text" maxlength="5000"
                   value="${view.historyEntry()}"
                   aria-invalid="${fieldErrors.invalid("dcis-blacklist-history-entry")}" aria-describedby="${fieldErrors.describedBy("dcis-blacklist-history-entry", null)}">
            @template.dcis.fragments.fieldError(errors = fieldErrors, id = "dcis-blacklist-history-entry")
        </div>
        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("action.save")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("action.cancel")}</a>
        </div>
    </form>
`)
