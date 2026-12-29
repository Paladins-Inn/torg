<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Input input
!{var relation = input.relation();}

<div class="mb-3 editorial-relationship" data-relationship>
    <label class="form-label" for="${input.id()}">${input.label()}@if(input.required()) <span class="codex-required" aria-hidden="true">(required)</span>@endif</label>
    <input type="hidden" name="${input.name()}.present" value="">
    @template.admin.fragments.selectControl(input = input, name = input.name() + ".selected",
            describedBy = input.describedBy(input.id() + "-help"))
    <div class="editorial-nojs mt-2" data-relationship-fallback>
        <label class="form-text d-block" for="${input.id()}-q">Find more records by name</label>
        <div class="input-group input-group-sm">
            <input class="form-control" type="search" id="${input.id()}-q" name="${input.name()}.q"
                   value="${relation.query()}" autocomplete="off">
            <button class="btn btn-outline-secondary" type="submit" id="${input.id()}-search"
                    formaction="${relation.fallbackPath()}" formnovalidate name="${input.name()}.offset" value="0">
                <i class="bi bi-search me-1" aria-hidden="true"></i>Search
            </button>
            @if(relation.nextOffset() != null)
                <button class="btn btn-outline-secondary" type="submit" formaction="${relation.fallbackPath()}"
                        formnovalidate name="${input.name()}.offset" value="${relation.nextOffset()}"
                        id="${input.id()}-more"><i class="bi bi-arrow-down-circle me-1" aria-hidden="true"></i>More results</button>
            @endif
        </div>
    </div>
    @template.admin.fragments.fieldProblem(input = input)
    <div class="form-text" id="${input.id()}-help">
        Only records within your editorial scope can be added or removed. Members outside your editorial scope are
        not shown and stay unchanged. Removing a member does not delete it.
        @if(relation.single())
            Choosing another group moves the entry; its current group must be within your editorial scope as well. Leaving the choice
            empty keeps the current group.
        @endif
    </div>
</div>
