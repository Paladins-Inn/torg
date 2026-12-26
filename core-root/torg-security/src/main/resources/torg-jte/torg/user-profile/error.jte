<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- An error of the profile pages (ADR-064): part of the error page and the answer to an HTMX request of a tab.

     view   the error.
     t      the texts. --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.ErrorView view
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t

<div class="alert alert-warning" role="alert">
    <h1 class="h5">${view.title()}</h1>
    <p class="mb-0">${view.message()}</p>
    @if(view.backUrl() != null)
        <a class="btn btn-sm btn-outline-secondary mt-3" href="${view.backUrl()}">${t.text("user-profile.action.back")}</a>
    @endif
</div>
