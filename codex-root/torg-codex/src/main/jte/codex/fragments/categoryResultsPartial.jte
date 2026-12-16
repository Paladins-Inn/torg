<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.TableViewModel model

@template.codex.fragments.categoryResults(model = model)
@if(model.filterPanel().hasFacets())
    @template.codex.fragments.filterCount(count = model.filterPanel().activeFacetCount(), oob = true)
@endif
