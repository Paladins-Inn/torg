<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- An error of the profile pages (ADR-064): part of the error page and the answer to an HTMX request of a tab.

     view   the error.
     t      the texts. --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.ErrorView view
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t

<%-- The shared script /torg/js/messages.js shows the message as a toast too (ADR-024). The text stays in the page: it
     explains why the page shows no profile. --%>
<div hidden data-torg-message="warning" data-torg-message-title="${view.title()}">${view.message()}</div>
<div class="alert alert-warning">
    <h1 class="h5">${view.title()}</h1>
    <p class="mb-0">${view.message()}</p>
    @if(view.backUrl() != null)
        <a class="btn btn-sm btn-outline-secondary mt-3" href="${view.backUrl()}"><i class="bi bi-arrow-left me-1" aria-hidden="true"></i>${t.text("user-profile.action.back")}</a>
    @endif
</div>
