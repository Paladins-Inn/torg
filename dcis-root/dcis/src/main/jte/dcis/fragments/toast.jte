<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A notification as toast (ADR-024, ADR-043). Its text comes from the bundles by the fixed code, never from the
     request. The toast has no ARIA live role of its own: dcis.js announces its title and text through the one global
     live region of the layout, so a screen reader hears it once (concept accessability.adoc).
     visible: the toast of a redirect, rendered visible so that it shows without JavaScript as well, and marked with its
     code; otherwise the content of a template that dcis.js clones for an HTMX request (dcis.notice). --%>
@import de.paladinsinn.torg.dcis.web.model.Notice
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param Notice notice
@param boolean visible
@param String loginUrl = null

!{var severity = notice.severity();}
<%-- A toast with the login link stays until closed, so a keyboard user can reach the link (WCAG 2.2.1, A11Y-15). --%>
!{var action = loginUrl != null;}
<div class="toast${visible ? " show" : ""} dcis-toast dcis-toast-${severity.cssName()} border-0 mb-2"
     data-dcis-notice="${visible ? notice.code() : null}"
     data-toast-init="pending"
     data-bs-autohide="${String.valueOf(severity.autoHide(action))}"
     data-bs-delay="${severity.delayMs(action)}">
    <div class="toast-header">
        <i class="bi ${severity.icon()} me-2" aria-hidden="true"></i>
        <strong class="me-auto">${t.text(severity.key())}</strong>
        <button type="button" class="btn-close dcis-toast-close" data-bs-dismiss="toast" aria-label="${t.text("notice.close")}"></button>
    </div>
    <div class="toast-body">
        <div class="dcis-toast-text">${t.text(notice.key())}</div>
        @if(loginUrl != null)
            <div class="mt-2 pt-2 border-top">
                <a class="btn btn-sm btn-light fw-semibold" href="${loginUrl}"><i class="bi bi-key-fill me-1" aria-hidden="true"></i>${t.text("nav.login")}</a>
            </div>
        @endif
    </div>
</div>
