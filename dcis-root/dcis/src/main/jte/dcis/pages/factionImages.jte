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
                @template.dcis.fragments.imageField(id = "f-" + field.kind(), fileName = field.kind() + "File",
                    urlName = field.kind() + "Url", removeName = field.kind() + "Remove", url = field.url(),
                    src = field.src(), alt = field.alt() == null ? t.text("factions.images.preview", field.legend()) : field.alt(),
                    uploadLabel = t.text("factions.images.upload"), uploadHint = field.hint(),
                    urlLabel = t.text("factions.images.url"), removeLabel = t.text("factions.images.remove"),
                    error = field.error(), accept = field.accept(), urlHint = t.text("factions.images.url.hint"),
                    previewClass = "dcis-image-preview dcis-faction-image-preview")
                <div class="mb-3">
                    <label class="form-label" for="f-${field.kind()}-alt">${t.text("factions.images.alt")}</label>
                    <input class="form-control${field.altError() != null ? " is-invalid" : ""}" id="f-${field.kind()}-alt"
                           name="${field.kind()}Alt" type="text" maxlength="250" value="${field.alt()}"
                           aria-describedby="f-${field.kind()}-alt-help${field.altError() != null ? " f-" + field.kind() + "-alt-error" : ""}">
                    <div class="form-text" id="f-${field.kind()}-alt-help">${t.text("factions.images.alt.hint")}</div>
                    @if(field.altError() != null)
                        <div class="invalid-feedback" id="f-${field.kind()}-alt-error">${field.altError()}</div>
                    @endif
                </div>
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
