<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param String modalId
@param String action
@param de.paladinsinn.torg.dcis.web.model.CsrfViewModel csrf
@param String title
@param String text
@param String confirm
@param String icon
@param String cancel
@param boolean danger

<div class="modal fade" id="${modalId}" tabindex="-1" aria-labelledby="${modalId}-title" aria-hidden="true">
    <div class="modal-dialog">
        <form class="modal-content" method="post" action="${action}">
            @if(csrf != null)
                <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
            @endif
            <div class="modal-header">
                <h2 class="modal-title h5" id="${modalId}-title">${title}</h2>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="${cancel}"></button>
            </div>
            <div class="modal-body">${text}</div>
            <div class="modal-footer">
                <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${cancel}</button>
                <button type="submit" class="btn ${danger ? "btn-danger" : "btn-warning"}"><i class="bi bi-${icon} me-1" aria-hidden="true"></i>${confirm}</button>
            </div>
        </form>
    </div>
</div>
