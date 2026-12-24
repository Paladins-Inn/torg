<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The image field of a form: the portrait of an operative and the title image of a mission, a report, and a note to
     operatives (web helper ImageFields). It shows the preview of the current image, a file input for the upload to the
     shared image function, a URL input, and a check box that removes the image. The form needs
     enctype="multipart/form-data".

     id          the prefix of the ids of the inputs, for example "f-image".
     fileName    the name of the file input; urlName the name of the URL input; removeName the name of the check box.
     url         the URL shown in the URL input (stored or submitted); null for none.
     src         the preview as the browser loads it; null for none.
     alt         the alternative text of the preview.
     icon        the Bootstrap icon of the empty preview.
     previewClass the classes of the preview box.
     error       the error of the field, for example an invalid upload; null for none.
     accept      the media types of the file input; the favicon of a faction accepts PNG only.
     urlHint     a hint below the URL input; null for none. --%>
@param String id
@param String fileName
@param String urlName
@param String removeName
@param String url
@param String src
@param String alt
@param String uploadLabel
@param String uploadHint
@param String urlLabel
@param String removeLabel
@param String icon = "bi-image"
@param String previewClass = "dcis-portrait dcis-image-preview"
@param String error = null
@param String accept = "image/png,image/jpeg,image/webp"
@param String urlHint = null

<div class="dcis-image-field">
    <div class="${previewClass} mb-3">
        @if(src != null)
            <img src="${src}" alt="${alt}" referrerpolicy="no-referrer">
        @else
            <i class="bi ${icon}" aria-hidden="true"></i>
        @endif
    </div>
    <div class="mb-3">
        <label class="form-label" for="${id}-file"><i class="bi bi-upload me-1" aria-hidden="true"></i>${uploadLabel}</label>
        <input class="form-control${error != null ? " is-invalid" : ""}" id="${id}-file" name="${fileName}" type="file"
               accept="${accept}" aria-describedby="${id}-help${error != null ? " " + id + "-error" : ""}">
        <div class="form-text" id="${id}-help">${uploadHint}</div>
        @if(error != null)
            <div class="invalid-feedback" id="${id}-error">${error}</div>
        @endif
    </div>
    <div class="mb-3">
        <label class="form-label" for="${id}-url">${urlLabel}</label>
        <input class="form-control" id="${id}-url" name="${urlName}" type="text" value="${url}" placeholder="https://"
               inputmode="url" aria-describedby="${urlHint == null ? null : id + "-url-help"}">
        @if(urlHint != null)
            <div class="form-text" id="${id}-url-help">${urlHint}</div>
        @endif
    </div>
    @if(src != null || (url != null && !url.isBlank()))
        <div class="form-check mb-3">
            <input class="form-check-input" id="${id}-remove" name="${removeName}" type="checkbox" value="true">
            <label class="form-check-label" for="${id}-remove">${removeLabel}</label>
        </div>
    @endif
</div>
