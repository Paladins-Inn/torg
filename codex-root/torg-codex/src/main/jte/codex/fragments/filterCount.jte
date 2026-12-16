<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param int count
@param boolean oob = false

<span id="catalog-filter-count" class="badge rounded-pill text-bg-dark" hidden="${count == 0}"
      hx-swap-oob="${oob ? "true" : null}">${count}<span class="visually-hidden"> ${count == 1 ? "active filter" : "active filters"}</span></span>
