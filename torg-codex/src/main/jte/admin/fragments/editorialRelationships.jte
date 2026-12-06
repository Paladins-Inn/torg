@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Input input
!{var relation = input.relation();}
!{var results = relation.results();}
!{boolean keep = relation.selected().isEmpty() && results.options().stream().noneMatch(option -> option.checked());}

<fieldset class="mb-3 editorial-relationship${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
          aria-describedby="${input.describedBy(input.id() + "-help")}" data-relationship>
    <legend class="form-label fs-6">${input.label()}</legend>
    <div class="mb-2">
        <span class="form-text d-block">${results.single() ? "Current group" : "Current members"}</span>
        @if(relation.members().isEmpty())
            <p class="form-text mb-0" id="${input.id()}-none">None that you can read.</p>
        @else
            <ul class="list-unstyled mb-0" id="${input.id()}-members">
                @for(var member : relation.members())
                    <li class="d-flex flex-wrap align-items-center gap-2 mb-1" id="${input.id()}-member-${member.value()}">
                        <span class="badge text-bg-light border">${member.label()}</span>
                        @if(member.editable())
                            <span class="form-check mb-0">
                                <input class="form-check-input" type="checkbox" name="${input.name()}.remove"
                                       value="${member.value()}" id="${input.id()}-remove-${member.value()}"
                                       checked="${member.removed()}">
                                <label class="form-check-label" for="${input.id()}-remove-${member.value()}">Remove</label>
                            </span>
                        @else
                            <span class="form-text">read only</span>
                        @endif
                    </li>
                @endfor
            </ul>
        @endif
    </div>
    <div>
        <label class="form-text d-block" for="${input.id()}-q">${results.single() ? "Choose another group" : "Add"}:
            search by name</label>
        <div class="input-group input-group-sm mb-2">
            <input class="form-control" type="search" id="${input.id()}-q" name="${input.name()}.q"
                   value="${relation.query()}" autocomplete="off" data-relationship-search
                   hx-get="${results.searchPath()}" hx-trigger="input changed delay:300ms, relationship-search"
                   hx-target="#${input.id()}-results" hx-swap="innerHTML" hx-sync="closest fieldset:replace">
            <button class="btn btn-outline-secondary" type="submit" id="${input.id()}-search"
                    formaction="${results.fallbackPath()}" formnovalidate name="${input.name()}.offset" value="0"
                    hx-get="${results.searchPath()}" hx-include="#${input.id()}-q" hx-target="#${input.id()}-results"
                    hx-swap="innerHTML" hx-sync="closest fieldset:replace">
                <i class="bi bi-search me-1"></i>Search
            </button>
        </div>
        <div id="${input.id()}-selected" data-relationship-selected>
            @if(results.single())
                <div class="form-check">
                    <input class="form-check-input" type="radio" name="${input.name()}.add" value=""
                           id="${input.id()}-keep" checked="${keep}">
                    <label class="form-check-label" for="${input.id()}-keep">Keep unchanged</label>
                </div>
            @endif
            @for(var option : relation.selected())
                <div class="form-check">
                    <input class="form-check-input" type="${results.single() ? "radio" : "checkbox"}"
                           name="${input.name()}.add" value="${option.value()}" id="${input.id()}-add-${option.value()}"
                           checked="${option.checked()}">
                    <label class="form-check-label" for="${input.id()}-add-${option.value()}">${option.label()}</label>
                </div>
            @endfor
        </div>
        <div class="border rounded p-2 editorial-relationship-choices" id="${input.id()}-results" aria-live="polite"
             data-relationship-results>
            @template.admin.fragments.editorialRelationshipChoices(results = results)
        </div>
    </div>
    @template.admin.fragments.fieldProblem(input = input)
    <div class="form-text" id="${input.id()}-help">
        Only records you may edit are offered and can be added or removed. Members you may read but not edit are
        marked read only; members outside your editorial scope are not shown. Both stay unchanged, and removing a
        member does not delete it.
        @if(results.single())
            Choosing another group moves the entry; its current group must be editable as well.
        @endif
    </div>
</fieldset>
