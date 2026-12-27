<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A toast has no ARIA live role of its own: notifications.js announces its title and text once through the one live
     region of the layout (ADR-024, A11Y-15). A toast with an action stays until the user closes it. --%>
@param java.util.List<de.paladinsinn.torg.codex.web.notification.ToastViewModel> toasts

@for(var toast : toasts)
    <div id="${toast.content().id()}"
         class="toast admin-toast admin-toast-${toast.presentation().severityKey()} border-0 mb-2"
         data-notification-id="${toast.content().notificationId()}"
         data-severity="${toast.presentation().severityKey()}"
         data-toast-init="pending"
         data-bs-autohide="${String.valueOf(toast.presentation().autoHide())}"
         data-bs-delay="${toast.presentation().delayMs()}">
        <div class="toast-header">
            <i class="bi ${toast.presentation().iconCss()} me-2" aria-hidden="true"></i>
            <strong class="me-auto">${toast.content().title()}</strong>
            <button type="button" class="btn-close codex-toast-close" data-bs-dismiss="toast" aria-label="Close"></button>
        </div>
        <div class="toast-body">
            <div>${toast.content().message()}</div>
            @if(toast.action() != null)
                <div class="mt-2 pt-2 border-top">
                    @if("reload".equals(toast.action().kind()))
                        <button type="button"
                                class="btn btn-sm btn-light fw-semibold"
                                data-toast-action="reload">
                            <i class="bi bi-arrow-clockwise me-1" aria-hidden="true"></i>${toast.action().label()}
                        </button>
                    @elseif(toast.action().targetPath() != null)
                        <a href="${toast.action().targetPath()}"
                           class="btn btn-sm btn-light fw-semibold">
                            ${toast.action().label()}
                        </a>
                    @endif
                </div>
            @endif
        </div>
    </div>
@endfor
