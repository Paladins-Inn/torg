<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The image field of a form (ADR-042, ADR-054), shared by the applications: the preview of the current image, a file
     input for the upload to the shared image function, an optional URL input, an optional check box that removes the
     image, and an optional input of the alternative text. The form needs enctype="multipart/form-data".

     The native inputs with their visible labels are the controls; they work with the keyboard and without JavaScript.
     The script /torg/js/image-field.js shows the drop text and adds drag-and-drop, paste, a preview of the chosen file,
     and hints on type and size; the server checks every image again. The script announces its status with the DOM
     event "torg:announce" (detail.message), which the application passes to its live region.

     With view.framingName() the field also offers the framing of the image (ADR-042): a focal point (default) or a
     frame, switched with a radio group. The ES module /torg/js/image-framing.js shows the framing, enables its inputs,
     and adds a marker and a Cropper.js selection on the preview; without it the inputs stay disabled and send nothing.
     The browser sends only the framing values (percent of the image), never a cut image. Without view.fileName() the
     field has no file input and only frames the stored image view.src().

     view   the view of the field (ImageFieldView).
     text   the UI texts by key, for example ImageFieldTexts.forLocale(locale). --%>
@param de.paladinsinn.torg.core.content.image.web.ImageFieldView view
@param java.util.function.Function<String, String> text

!{var id = view.id();}
<div class="torg-image-field" id="${id}-field" data-torg-image-field
     data-accept="${view.accept()}" data-max-size="${view.maxSize()}" data-url-drop="${view.urlDrop() ? "true" : null}"
     data-text-chosen="${text.apply("images.field.chosen")}"
     data-text-preview="${text.apply("images.field.preview.chosen")}"
     data-text-url-inserted="${text.apply("images.field.url-inserted")}"
     data-text-no-image="${text.apply("images.field.no-image")}"
     data-text-type="${text.apply("images.field.type")}"
     data-text-size="${text.apply("images.field.size")}">
    <div class="${view.previewClass()} mb-3" id="${id}-preview">
        @if(view.src() != null)
            <img src="${view.src()}" alt="${view.alt() != null ? view.alt() : text.apply("images.field.preview.current")}" referrerpolicy="no-referrer">
        @else
            <i class="bi ${view.icon()}" aria-hidden="true"></i>
        @endif
    </div>
    @if(view.hasFile())
        <div class="torg-image-drop mb-3">
            <p class="torg-image-drop-text form-text border border-2 rounded p-3 text-center mb-2" id="${id}-drop" hidden>
                <i class="bi bi-cloud-arrow-up me-1" aria-hidden="true"></i>${text.apply(view.urlDrop() ? "images.field.drop.url" : "images.field.drop")}
            </p>
            <label class="form-label" for="${id}-file"><i class="bi bi-upload me-1" aria-hidden="true"></i>${view.uploadLabel() != null ? view.uploadLabel() : text.apply("images.field.upload")}</label>
            <input class="form-control${view.error() != null ? " is-invalid" : ""}" id="${id}-file" name="${view.fileName()}" type="file"
                   accept="${view.accept()}" aria-describedby="${view.fileDescribedBy()}"
                   aria-invalid="${view.error() != null ? "true" : null}">
            @if(view.uploadHint() != null)
                <div class="form-text" id="${id}-help">${view.uploadHint()}</div>
            @endif
            <div class="invalid-feedback" id="${id}-client-error" hidden></div>
            @if(view.error() != null)
                <div class="invalid-feedback" id="${id}-error">${view.error()}</div>
            @endif
        </div>
    @endif
    @if(view.hasUrl())
        <div class="mb-3">
            <label class="form-label" for="${id}-url">${view.urlLabel() != null ? view.urlLabel() : text.apply("images.field.url")}</label>
            <input class="form-control${view.urlError() != null ? " is-invalid" : ""}" id="${id}-url" name="${view.urlName()}"
                   type="${view.urlType()}" value="${view.url()}" placeholder="${view.urlPlaceholder()}" inputmode="url"
                   aria-describedby="${view.urlDescribedBy()}" aria-invalid="${view.urlError() != null ? "true" : null}">
            @if(view.urlHint() != null)
                <div class="form-text" id="${id}-url-help">${view.urlHint()}</div>
            @endif
            @if(view.urlError() != null)
                <div class="invalid-feedback" id="${id}-url-error">${view.urlError()}</div>
            @endif
        </div>
    @endif
    @if(view.removable())
        <div class="form-check mb-3">
            <input class="form-check-input" id="${id}-remove" name="${view.removeName()}" type="checkbox" value="true">
            <label class="form-check-label" for="${id}-remove">${view.removeLabel() != null ? view.removeLabel() : text.apply("images.field.remove")}</label>
        </div>
    @endif
    @if(view.hasAlt())
        <div class="mb-3">
            <label class="form-label" for="${id}-alt">${view.altLabel() != null ? view.altLabel() : text.apply("images.field.alt")}</label>
            <input class="form-control${view.altError() != null ? " is-invalid" : ""}" id="${id}-alt" name="${view.altName()}"
                   type="text" maxlength="${view.altMaxLength()}" value="${view.altValue()}"
                   aria-describedby="${view.altDescribedBy()}" aria-invalid="${view.altError() != null ? "true" : null}">
            @if(view.altHint() != null)
                <div class="form-text" id="${id}-alt-help">${view.altHint()}</div>
            @endif
            @if(view.altError() != null)
                <div class="invalid-feedback" id="${id}-alt-error">${view.altError()}</div>
            @endif
        </div>
    @endif
    @if(view.hasFraming())
        !{var fn = view.framingName();}
        !{var framing = view.framingOrCentre();}
        <fieldset class="torg-image-framing border rounded p-3 mb-3" id="${id}-framing" data-torg-image-framing hidden
                  aria-describedby="${id}-framing-help" data-framing-known="${view.framing() != null ? "true" : null}"
                  data-text-marker="${text.apply("images.framing.marker")}"
                  data-text-mode="${text.apply("images.framing.mode-changed")}"
                  data-text-aspect="${text.apply("images.framing.aspect-changed")}"
                  data-text-frame="${text.apply("images.framing.frame-label")}"
                  data-text-no-image="${text.apply("images.framing.no-image")}">
            <legend class="form-label fs-6">${text.apply("images.framing")}</legend>
            <p class="form-text" id="${id}-framing-help">${text.apply("images.framing.hint")}</p>
            <fieldset class="mb-2">
                <legend class="form-label small mb-1">${text.apply("images.framing.mode")}</legend>
                <div class="form-check form-check-inline">
                    <input class="form-check-input" type="radio" id="${id}-mode-focal" name="${fn}Mode" value="FOCAL_POINT"
                           checked="${!view.frameMode()}" disabled>
                    <label class="form-check-label" for="${id}-mode-focal">${text.apply("images.framing.focal")}</label>
                </div>
                <div class="form-check form-check-inline">
                    <input class="form-check-input" type="radio" id="${id}-mode-frame" name="${fn}Mode" value="FRAME"
                           checked="${view.frameMode()}" disabled>
                    <label class="form-check-label" for="${id}-mode-frame">${text.apply("images.framing.frame")}</label>
                </div>
            </fieldset>
            <div class="torg-image-framing-stage mb-2" id="${id}-stage" data-framing-stage></div>
            <div class="row g-2 mb-2" data-framing-panel="FOCAL_POINT">
                <div class="col-6">
                    <label class="form-label small" for="${id}-focal-x">${text.apply("images.framing.focal.x")}</label>
                    <input class="form-control form-control-sm" type="number" id="${id}-focal-x" name="${fn}FocalX"
                           data-framing="focal-x" min="0" max="100" step="0.1" value="${view.percent(framing.focalX())}" disabled>
                </div>
                <div class="col-6">
                    <label class="form-label small" for="${id}-focal-y">${text.apply("images.framing.focal.y")}</label>
                    <input class="form-control form-control-sm" type="number" id="${id}-focal-y" name="${fn}FocalY"
                           data-framing="focal-y" min="0" max="100" step="0.1" value="${view.percent(framing.focalY())}" disabled>
                </div>
            </div>
            <div class="row g-2 mb-2" data-framing-panel="FRAME">
                <div class="col-6 col-md-3">
                    <label class="form-label small" for="${id}-crop-x">${text.apply("images.framing.crop.x")}</label>
                    <input class="form-control form-control-sm" type="number" id="${id}-crop-x" name="${fn}CropX"
                           data-framing="crop-x" min="0" max="100" step="0.1" value="${view.percent(framing.cropX())}" disabled>
                </div>
                <div class="col-6 col-md-3">
                    <label class="form-label small" for="${id}-crop-y">${text.apply("images.framing.crop.y")}</label>
                    <input class="form-control form-control-sm" type="number" id="${id}-crop-y" name="${fn}CropY"
                           data-framing="crop-y" min="0" max="100" step="0.1" value="${view.percent(framing.cropY())}" disabled>
                </div>
                <div class="col-6 col-md-3">
                    <label class="form-label small" for="${id}-crop-width">${text.apply("images.framing.crop.width")}</label>
                    <input class="form-control form-control-sm" type="number" id="${id}-crop-width" name="${fn}CropWidth"
                           data-framing="crop-width" min="0" max="100" step="0.1" value="${view.percent(framing.cropWidth())}" disabled>
                </div>
                <div class="col-6 col-md-3">
                    <label class="form-label small" for="${id}-crop-height">${text.apply("images.framing.crop.height")}</label>
                    <input class="form-control form-control-sm" type="number" id="${id}-crop-height" name="${fn}CropHeight"
                           data-framing="crop-height" min="0" max="100" step="0.1" value="${view.percent(framing.cropHeight())}" disabled>
                </div>
                <div class="col-12 d-flex flex-wrap gap-2 align-items-center">
                    <div class="btn-group btn-group-sm flex-wrap" role="group" aria-label="${text.apply("images.framing.aspect")}">
                        <button type="button" class="btn btn-outline-secondary" data-aspect="" disabled>${text.apply("images.framing.aspect.free")}</button>
                        @for(var aspect : view.aspectRatios())
                            <button type="button" class="btn btn-outline-secondary" data-aspect="${aspect.replace(':', '/')}" disabled>${aspect}</button>
                        @endfor
                    </div>
                    <button type="button" class="btn btn-sm btn-outline-secondary" data-framing-reset disabled><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${text.apply("images.framing.reset")}</button>
                </div>
            </div>
        </fieldset>
    @endif
</div>
