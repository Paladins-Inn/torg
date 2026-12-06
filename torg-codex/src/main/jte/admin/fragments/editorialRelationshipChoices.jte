@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Results results

@if(results.options().isEmpty() && results.offset() == 0)
    <p class="form-text mb-0" id="${results.id()}-unavailable">No matching record can be added with your editorial
        permissions.</p>
@endif
@for(var option : results.options())
    <div class="form-check">
        <input class="form-check-input" type="${results.single() ? "radio" : "checkbox"}" name="${results.name()}.add"
               value="${option.value()}" id="${results.id()}-add-${option.value()}" checked="${option.checked()}">
        <label class="form-check-label" for="${results.id()}-add-${option.value()}">${option.label()}</label>
    </div>
@endfor
@if(results.nextOffset() != null)
    <button class="btn btn-link btn-sm px-0" type="submit" formaction="${results.fallbackPath()}" formnovalidate
            name="${results.name()}.offset" value="${results.nextOffset()}" hx-get="${results.searchPath()}"
            hx-include="#${results.id()}-q" hx-target="this" hx-swap="outerHTML" hx-sync="closest fieldset:replace"
            data-relationship-more>More results</button>
@endif
