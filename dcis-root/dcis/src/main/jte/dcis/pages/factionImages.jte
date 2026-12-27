<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The image form of a faction (ADR-042, ADR-043): logo, favicon, and symbol image, each uploaded or given as https
     URL of another website, which the server downloads once; with an alternative text and a preview. --%>
@param de.paladinsinn.torg.dcis.web.model.FactionImagesFormView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
!{var heading = t.text("factions.images.form.heading", view.name());}
@template.dcis.layout.page(frame = view.frame(), title = heading, content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-image me-2" aria-hidden="true"></i>${heading}</h1>
    </div>
    <p>${t.text("factions.images.intro")}</p>

    @if(!view.errors().isEmpty())
        <div class="alert alert-danger" role="alert">
            <strong>${t.text("factions.form.errors")}</strong>
            <ul class="mb-0">
                @for(var error : view.errors())
                    <li>${error}</li>
                @endfor
            </ul>
        </div>
    @endif

    <form method="post" action="${view.action()}" enctype="multipart/form-data" novalidate>
        @if(csrf != null)
            <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
        @endif
        @for(var field : view.fields())
            <fieldset class="mb-4 dcis-faction-image-field" id="f-${field.kind()}">
                <legend class="h5">${field.legend()}</legend>
                <p class="form-text" id="f-${field.kind()}-hint">${field.hint()}</p>
                @template.torg.images.imageField(view = de.paladinsinn.torg.dcis.web.ImageFieldViews.faction(t, field,
                    view.urlImport()),
                    text = de.paladinsinn.torg.dcis.web.ImageFieldViews.texts(t))
            </fieldset>
        @endfor
        <div class="mb-3">
            <label class="form-label" for="f-history-entry">${t.text("form.history-entry")}</label>
            <input class="form-control" id="f-history-entry" name="historyEntry" type="text" maxlength="5000"
                   value="${view.historyEntry()}">
        </div>
        <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("action.save")}</button>
            <a class="btn btn-outline-secondary" href="${view.cancelUrl()}">${t.text("action.cancel")}</a>
        </div>
    </form>
`)
