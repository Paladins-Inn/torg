<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The toasts of the notification channel and of the request, with the shared toast of torg-content (ADR-024). --%>
@param java.util.List<de.paladinsinn.torg.codex.web.notification.ToastViewModel> toasts

@for(var toast : toasts)
    @template.torg.messages.toast(toast = toast.view(), text = de.paladinsinn.torg.core.content.message.MessageTexts.forLocale(java.util.Locale.UK))
@endfor
