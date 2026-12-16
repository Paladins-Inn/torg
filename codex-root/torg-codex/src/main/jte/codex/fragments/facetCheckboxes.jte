<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.FilterPanelViewModel.GroupingFacetGroup group

<div class="col-12 col-md-6" data-facet="${group.dimension().getTag()}">
    <div class="small fw-semibold mb-1">${group.label()}</div>
    <div class="d-flex flex-wrap gap-2">
        @for(var opt : group.options())
            <div class="form-check form-check-inline mb-0">
                <input class="form-check-input"
                       type="checkbox"
                       id="chk-${group.dimension().getTag()}-${opt.key()}"
                       name="${group.queryParam()}"
                       value="${opt.key()}"
                       checked="${opt.selected()}">
                <label class="form-check-label small"
                       for="chk-${group.dimension().getTag()}-${opt.key()}">${opt.label()}</label>
            </div>
        @endfor
    </div>
</div>
