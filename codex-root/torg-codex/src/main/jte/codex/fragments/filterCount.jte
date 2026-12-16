@param int count
@param boolean oob = false

<span id="catalog-filter-count" class="badge rounded-pill text-bg-dark" hidden="${count == 0}"
      hx-swap-oob="${oob ? "true" : null}">${count}<span class="visually-hidden"> ${count == 1 ? "active filter" : "active filters"}</span></span>
