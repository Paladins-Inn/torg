<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Preview preview

<%-- The preview is no live region and holds no live roles (A11Y-20): editorial-editor.js announces the short text of
     data-announce through the live region of the layout after each preview. --%>
<section class="card border-info editorial-preview-card" aria-labelledby="editorial-preview-title"
         data-announce="${"UNAVAILABLE".equals(preview.visibility()) ? "The draft cannot be previewed."
                 : "Preview updated."}">
    <div class="card-header d-flex align-items-center">
        <i class="bi bi-eye me-2" aria-hidden="true"></i>
        <h2 class="h6 mb-0" id="editorial-preview-title">Simulated reader</h2>
        <span class="badge text-bg-secondary ms-auto">Owns: ${String.join(", ", preview.products())}</span>
    </div>
    <div class="card-body">
        <p class="small text-muted">Unsaved preview of the draft. It changes neither the catalog nor any reader's access.</p>
        @if(!preview.ownerships().isEmpty())
            <fieldset class="editorial-preview-ownership mb-3">
                <legend class="form-label fs-6 mb-1">Simulated ownership</legend>
                <p class="form-text mt-0 mb-1">The free tier is always owned. The switches affect only this preview.</p>
                @for(var ownership : preview.ownerships())
                    <div class="form-check form-switch">
                        <input class="form-check-input" type="checkbox" role="switch" form="editorial-form"
                               name="preview.owned" value="${ownership.value()}" id="preview-owned-${ownership.value()}"
                               checked="${ownership.checked()}" data-preview-owned>
                        <label class="form-check-label" for="preview-owned-${ownership.value()}">Owns ${ownership.label()}</label>
                    </div>
                @endfor
            </fieldset>
        @endif
        @if("UNAVAILABLE".equals(preview.visibility()))
            <div class="alert alert-warning mb-0">
                The draft cannot be previewed.
                @if(!preview.problems().isEmpty())
                    <ul class="mb-0">
                        @for(var problem : preview.problems())
                            <li>${problem}</li>
                        @endfor
                    </ul>
                @endif
            </div>
            @if(!preview.fields().isEmpty())
                <ul hidden data-field-problems>
                    @for(var field : preview.fields())
                        <li data-input="${field.input()}">${field.message()}</li>
                    @endfor
                </ul>
            @endif
        @elseif("TEASER".equals(preview.visibility()))
            <div class="alert alert-secondary mb-0">This reader would see the purchase teaser instead of the entry.</div>
        @elseif("HIDDEN".equals(preview.visibility()))
            <div class="alert alert-secondary mb-0">Without a publication assignment, readers cannot see this entry.</div>
        @else
            <dl class="row mb-0">
                @for(var section : preview.sections())
                    @if(section.html() == null)
                        <dt class="col-sm-3">${section.label()}</dt>
                        <dd class="col-sm-9">${section.text()}</dd>
                    @endif
                @endfor
            </dl>
            @for(var section : preview.sections())
                @if(section.html() != null)
                    <div class="editorial-preview-prose">$unsafe{section.html()}</div>
                @endif
            @endfor
        @endif
    </div>
</section>
