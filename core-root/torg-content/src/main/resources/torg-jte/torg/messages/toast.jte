<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- One shared toast (ADR-024). It has no ARIA live role of its own: /torg/js/messages.js announces its title and text
     once through the one live region of the layout. A toast with an action stays until the user closes it.

     toast   the toast (ToastView).
     text    the UI texts by key, for example MessageTexts.forLocale(locale). --%>
@param de.paladinsinn.torg.core.content.message.ToastView toast
@param java.util.function.Function<String, String> text

!{var action = toast.action();}
<div class="toast${toast.visible() ? " show" : ""} torg-toast torg-toast-${toast.severity().key()} border-0 mb-2"
     id="${toast.id()}"
     data-notification-id="${toast.notificationId()}"
     data-torg-toast-code="${toast.code()}"
     data-severity="${toast.severity().key()}"
     data-toast-init="pending"
     data-bs-autohide="${String.valueOf(toast.autoHide())}"
     data-bs-delay="${toast.delayMs()}">
    <div class="toast-header">
        <i class="bi ${toast.severity().icon()} me-2" aria-hidden="true"></i>
        <strong class="me-auto">${toast.title()}</strong>
        <button type="button" class="btn-close torg-toast-close" data-bs-dismiss="toast" aria-label="${text.apply("messages.close")}"></button>
    </div>
    <div class="toast-body">
        <div class="torg-toast-text">${toast.text()}</div>
        @if(action != null)
            <div class="mt-2 pt-2 border-top">
                @if(action.href() == null)
                    <button type="button" class="btn btn-sm btn-light fw-semibold" data-toast-action="reload">@if(action.icon() != null)<i class="bi ${action.icon()} me-1" aria-hidden="true"></i>@endif${action.label()}</button>
                @else
                    <a class="btn btn-sm btn-light fw-semibold" href="${action.href()}">@if(action.icon() != null)<i class="bi ${action.icon()} me-1" aria-hidden="true"></i>@endif${action.label()}</a>
                @endif
            </div>
        @endif
    </div>
</div>
