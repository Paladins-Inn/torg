<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The matches of the DCIS link picker (ADR-065). Each match has a button that cen-editor.js binds to the insertion at
     the cursor, and the Markdown link to copy. The page announces the number of matches. --%>
@param de.paladinsinn.torg.cen.web.editor.LinkResults links

<p class="form-text mb-1" data-cen-link-count>${links.count()}</p>
@if(!links.options().isEmpty())
    <ul class="cen-link-options">
        @for(var option : links.options())
            <li>
                <span class="cen-kind">${option.kind()}</span>
                <span class="cen-link-name">${option.name()}</span>
                <button type="button" class="btn btn-sm cen-button" data-cen-insert-markdown="${option.markdown()}" hidden><i class="bi bi-link-45deg me-1" aria-hidden="true"></i>${option.insert()}</button>
                <code class="cen-code">${option.markdown()}</code>
            </li>
        @endfor
    </ul>
@endif
