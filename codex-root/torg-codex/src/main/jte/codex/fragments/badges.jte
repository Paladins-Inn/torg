<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param java.util.List<de.paladinsinn.torg.codex.web.codex.model.CosmBadgeViewModel> cosms = java.util.List.of()
@param String clearanceSymbol = null
@param String clearanceName = null

@if(clearanceSymbol != null && !clearanceSymbol.isBlank())
    <%-- The letter alone has no text for a screen reader, and the title reaches neither the keyboard nor touch, so the
         name of the clearance follows as a visually hidden text (A11Y-26). --%>
    <span class="badge text-bg-dark clearance-badge"
          title="${clearanceName != null ? "Clearance: " + clearanceName : "Clearance"}"><span
            aria-hidden="true">${clearanceSymbol}</span><span class="visually-hidden">Clearance${clearanceName != null
            ? " " + clearanceName : ""}</span></span>
@endif
@for(var cosm : cosms)
    <a href="/cosms/${cosm.slug()}" class="${cosm.cssClass()} text-decoration-none me-1">${cosm.label()}</a>
@endfor
