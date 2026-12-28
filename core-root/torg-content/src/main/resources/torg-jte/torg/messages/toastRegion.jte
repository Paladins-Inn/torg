<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The toast region of a layout (ADR-024): it holds the toasts of the page and the texts and settings of
     /torg/js/messages.js. A page has one toast region and one live region, which is empty at page load.

     id               the id of the region.
     storageKey       the prefix of the keys in the session storage, one per application, for example "torg.dcis".
     history          whether the page is rendered for a signed-in user; false clears the history of the tab.
     owner            an opaque value of the signed-in user, for example from MessageHistoryOwner of torg-security; the
                      script discards the history of another owner. Without it, the history stays off.
     text             the UI texts by key, for example MessageTexts.forLocale(locale).
     live             the id of the live region of the layout.
     main             the id of the main landmark, which takes the focus of the last closed toast.
     requestFailures  whether the script shows a toast for a failed htmx request; false if the application does.
     toasts           further toasts of the application; null for none.

     The region takes the toasts of the user (UserToasts): those of the request and those that a redirect kept for this
     page. They are rendered visible, so they show without JavaScript. --%>
@param String id
@param String storageKey
@param boolean history
@param String owner = null
@param java.util.function.Function<String, String> text
@param String live
@param String main
@param boolean requestFailures = true
@param gg.jte.Content toasts = null

<div id="${id}" class="toast-container position-fixed p-3 torg-toast-region" data-torg-toast-region
     data-storage-key="${storageKey}" data-notification-history="${String.valueOf(history)}"
     data-history-owner="${owner}"
     data-live="${live}" data-main="${main}" data-request-failures="${String.valueOf(requestFailures)}"
     data-text-close="${text.apply("messages.close")}"
     data-text-info="${text.apply("messages.severity.info")}" data-text-success="${text.apply("messages.severity.success")}"
     data-text-warning="${text.apply("messages.severity.warning")}" data-text-error="${text.apply("messages.severity.error")}"
     data-text-failed-title="${text.apply("messages.request-failed.title")}"
     data-text-failed="${text.apply("messages.request-failed.text")}"
     data-text-bell="${text.apply("messages.bell")}" data-text-unread="${text.apply("messages.bell.unread")}">
    @for(var toast : de.paladinsinn.torg.core.content.message.UserToasts.forPage(java.util.Locale.forLanguageTag(text.apply("messages.language"))))
        @template.torg.messages.toast(toast = toast, text = text)
    @endfor
    @if(toasts != null)${toasts}@endif
</div>
