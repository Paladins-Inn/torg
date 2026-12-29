<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Links links
<%-- editorial-editor.js announces the text of data-announce through the live region of the layout (A11Y-20). --%>
<span hidden data-announce="${links.options().isEmpty() ? "No matching record." : links.options().size()
        + (links.options().size() == 1 ? " matching record" : " matching records") + (links.more() ? ", more match." : ".")}"></span>

@if(links.options().isEmpty())
    <p class="form-text mb-0">No matching record can be linked with your editorial permissions.</p>
@endif
@for(var link : links.options())
    <button class="list-group-item list-group-item-action py-1 small" type="button" data-codex-link="${link.value()}">
        <i class="bi bi-link-45deg me-1" aria-hidden="true"></i>${link.label()} <code class="ms-1">${link.value()}</code>
    </button>
@endfor
@if(links.more())
    <p class="form-text mb-0">More records match; refine the search.</p>
@endif
