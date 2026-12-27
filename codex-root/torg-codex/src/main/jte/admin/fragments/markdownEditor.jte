<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Input input

<div class="mb-3 editorial-markdown${input.invalid() ? " editorial-field-invalid" : ""}">
    <label class="form-label" for="${input.id()}" id="${input.id()}-label">${input.label()}@if(input.required()) <span class="codex-required" aria-hidden="true">(required)</span>@endif</label>
    <%-- Shown by editorial-editor.js once EasyMDE captures Tab for list indentation (A11Y-30). --%>
    <div class="form-text mt-0 mb-1" id="${input.id()}-keys" data-editor-keys hidden>
        Press Escape, then Tab or Shift+Tab, to leave the editor.
    </div>
    <textarea class="form-control font-monospace${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
              name="${input.name()}" rows="14" data-markdown-editor aria-describedby="${input.describedBy(input.id() + "-help")}"
              aria-invalid="${input.invalid() ? "true" : null}" required="${input.required()}">
${input.value()}</textarea>
    @template.admin.fragments.fieldProblem(input = input)
    <div class="form-text" id="${input.id()}-help">
        Markdown source. Codex conditions, references, game tokens and embedded HTML stay exactly as written.
    </div>
    @if(!input.markers().isEmpty() || !input.links().isEmpty())
        <div class="editorial-markup-tools border rounded p-2 mt-2" data-markup-tools hidden>
            @if(!input.markers().isEmpty())
                <label class="form-label small mb-1" for="${input.id()}-marker">Publication for owner and non-owner
                    conditions</label>
                <select class="form-select form-select-sm" id="${input.id()}-marker" data-marker-publication
                        aria-describedby="${input.id()}-marker-help">
                    @for(var marker : input.markers())
                        <option value="${marker.value()}">${marker.label()}</option>
                    @endfor
                </select>
                <div class="form-text" id="${input.id()}-marker-help">
                    The condition buttons wrap the selected text in a passage for owners or for non-owners of this
                    publication.
                </div>
            @endif
            @if(!input.links().isEmpty())
                <div class="mt-2" id="${input.id()}-link-picker" data-link-picker hidden>
                    <label class="form-label small mb-1" for="${input.id()}-link-search">Codex link target</label>
                    <div class="input-group input-group-sm">
                        <select class="form-select editorial-link-area" data-link-area aria-label="Category of the link target">
                            @for(var area : input.links())
                                <option value="${area.value()}" selected="${area.checked()}">${area.label()}</option>
                            @endfor
                        </select>
                        <input class="form-control" type="search" id="${input.id()}-link-search" data-link-search
                               placeholder="Search by name" autocomplete="off">
                    </div>
                    <%-- Refused link searches carry their safe reason, shown below the search box (FR-021). --%>
                    <%-- No live region (A11Y-20): editorial-editor.js announces the number of matches. --%>
                    <div class="list-group list-group-flush mt-1 editorial-link-results" data-link-results
                         hx-status:403="swap:innerHTML" hx-status:409="swap:innerHTML"
                         hx-status:422="swap:innerHTML"></div>
                </div>
            @endif
        </div>
    @endif
</div>
