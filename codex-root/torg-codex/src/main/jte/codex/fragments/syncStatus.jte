<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.codex.web.notification.SyncIndicator

@param SyncIndicator indicator

@if(indicator == SyncIndicator.RUNNING)
    <span class="badge rounded-pill text-bg-info codex-sync-badge" data-sync-state="running">
        <span class="spinner-border spinner-border-sm me-1" aria-hidden="true"></span>Loading library…
    </span>
    <button type="button" class="btn btn-sm btn-outline-light w-100 mt-1" data-sync-cancel
            aria-label="Cancel the library sync">
        <i class="bi bi-x-circle me-1" aria-hidden="true"></i>Cancel sync
    </button>
@elseif(indicator == SyncIndicator.UPDATED)
    <button type="button" class="btn btn-sm btn-success fw-semibold codex-sync-badge" data-sync-state="updated"
            data-reload-page>
        <i class="bi bi-arrow-clockwise me-1" aria-hidden="true"></i>Library updated – Reload
    </button>
@elseif(indicator == SyncIndicator.FAILED)
    <span class="badge rounded-pill text-bg-danger codex-sync-badge" data-sync-state="failed">
        <i class="bi bi-exclamation-octagon-fill me-1" aria-hidden="true"></i>Library sync failed
    </span>
@elseif(indicator == SyncIndicator.REAUTH_REQUIRED)
    <a class="badge rounded-pill text-bg-warning text-decoration-none codex-sync-badge" data-sync-state="reauth"
       href="/login">
        <i class="bi bi-key-fill me-1" aria-hidden="true"></i>Sign in again
    </a>
@elseif(indicator == SyncIndicator.INTERRUPTED)
    <span class="badge rounded-pill text-bg-warning codex-sync-badge" data-sync-state="interrupted">
        <span class="spinner-border spinner-border-sm me-1" aria-hidden="true"></span>Library sync restarting…
    </span>
    <button type="button" class="btn btn-sm btn-outline-light w-100 mt-1" data-sync-cancel
            aria-label="Cancel the library sync">
        <i class="bi bi-x-circle me-1" aria-hidden="true"></i>Cancel sync
    </button>
@elseif(indicator == SyncIndicator.CANCELLING)
    <span class="badge rounded-pill text-bg-secondary codex-sync-badge" data-sync-state="cancelling">
        <span class="spinner-border spinner-border-sm me-1" aria-hidden="true"></span>Cancelling library sync…
    </span>
@endif
