<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The bell with the notification history of the current tab (ADR-024). /torg/js/messages.js fills the list from the
     session storage; show the bell only on pages that are rendered for a signed-in user.

     text         the UI texts by key, for example MessageTexts.forLocale(locale).
     inSidebar    whether the bell stands in the sidebar: the list then opens beside the sidebar.
     labelled     whether the button shows its name next to the icon.
     buttonClass  the Bootstrap variant of the button. --%>
@param java.util.function.Function<String, String> text
@param boolean inSidebar = false
@param boolean labelled = false
@param String buttonClass = "btn-outline-light"

<div class="torg-bell ${inSidebar ? "dropend" : "dropdown"}${labelled ? " torg-bell-labelled" : ""}" data-notification-bell>
    <button type="button" class="btn btn-sm ${buttonClass} torg-bell-button"
            data-bs-toggle="dropdown" data-bs-auto-close="outside" aria-expanded="false"
            data-bs-popper-config='{"strategy":"fixed"}'
            aria-label="${text.apply("messages.bell")}">
        <i class="bi bi-bell-fill" aria-hidden="true"></i>
        @if(labelled)<span class="ms-1">${text.apply("messages.bell")}</span>@endif
        <span class="badge rounded-pill text-bg-danger torg-bell-unread d-none" data-notification-unread aria-hidden="true">0</span>
    </button>
    <div class="dropdown-menu ${inSidebar ? "" : "dropdown-menu-end"} p-0 torg-bell-menu">
        <div class="d-flex justify-content-between align-items-center px-3 py-2 torg-bell-head">
            <strong class="small">${text.apply("messages.bell")}</strong>
            <button type="button" class="btn btn-link btn-sm p-1" data-notification-clear><i class="bi bi-trash me-1" aria-hidden="true"></i>${text.apply("messages.bell.clear")}</button>
        </div>
        <ul class="list-unstyled mb-0 torg-bell-list" data-notification-list></ul>
        <p class="small px-3 py-3 mb-0" data-notification-empty>${text.apply("messages.bell.empty")}</p>
    </div>
</div>
