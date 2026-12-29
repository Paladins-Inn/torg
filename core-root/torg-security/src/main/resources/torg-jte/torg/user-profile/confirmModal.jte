<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A Bootstrap confirmation dialog that sends a POST form (ADR-020, ADR-064).

     modalId  the id of the dialog.
     action   the URL of the form.
     csrf     the CSRF token; null for none.
     title    the title.
     text     the question.
     confirm  the label of the confirming button.
     icon     the icon class of the confirming button, the icon of the button that opens the dialog.
     t        the texts. --%>
@param String modalId
@param String action
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.Csrf csrf
@param String title
@param String text
@param String confirm
@param String icon
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t

<div class="modal fade" id="${modalId}" tabindex="-1" aria-labelledby="${modalId}-title" aria-hidden="true">
    <div class="modal-dialog">
        <form method="post" action="${action}" class="modal-content">
            @if(csrf != null)
                <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
            @endif
            <div class="modal-header">
                <h2 class="modal-title h5" id="${modalId}-title">${title}</h2>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="${t.text("user-profile.action.cancel")}"></button>
            </div>
            <div class="modal-body">${text}</div>
            <div class="modal-footer">
                <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("user-profile.action.cancel")}</button>
                <button type="submit" class="btn btn-danger"><i class="bi ${icon} me-1" aria-hidden="true"></i>${confirm}</button>
            </div>
        </form>
    </div>
</div>
