@param de.paladinsinn.torg.codex.web.codex.model.TableViewModel model

@template.codex.fragments.categoryResults(model = model)
@if(model.filterPanel().hasFacets())
    @template.codex.fragments.filterCount(count = model.filterPanel().activeFacetCount(), oob = true)
@endif
