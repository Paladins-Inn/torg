<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param boolean inSidebar = false

<div class="codex-notification-bell ${inSidebar ? "dropend" : "dropdown"}" data-notification-bell>
    <button type="button" class="btn btn-sm btn-outline-light position-relative codex-notification-bell-button"
            data-bs-toggle="dropdown" data-bs-auto-close="outside" aria-expanded="false"
            data-bs-popper-config='{"strategy":"fixed"}'
            aria-label="Notifications" title="Notifications">
        <i class="bi bi-bell-fill" aria-hidden="true"></i>
        <span class="position-absolute top-0 start-100 translate-middle badge rounded-pill text-bg-danger d-none"
              data-notification-unread aria-hidden="true">0</span>
    </button>
    <div class="dropdown-menu ${inSidebar ? "" : "dropdown-menu-end"} p-0 codex-notification-menu">
        <div class="d-flex justify-content-between align-items-center px-3 py-2 border-bottom">
            <strong class="small">Notifications</strong>
            <button type="button" class="btn btn-link btn-sm p-0" data-notification-clear>Clear</button>
        </div>
        <ul class="list-unstyled mb-0 codex-notification-list" data-notification-list></ul>
        <p class="small px-3 py-3 mb-0" data-notification-empty>No notifications in this tab yet.</p>
    </div>
</div>
