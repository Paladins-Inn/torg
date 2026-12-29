<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.ImagesPage page

@template.admin.layout.page(title = page.chrome().title(), csrf = page.chrome().csrf(), toastRegion = page.chrome().toasts(), editor = page.chrome().editor(), areas = page.chrome().areas(), scripts = @`
    <script src="/torg/js/image-field.js"></script>
`, content = @`
    <nav aria-label="breadcrumb">
        <ol class="breadcrumb">
            <li class="breadcrumb-item"><a href="/admin/catalog/${page.area()}">${page.areaLabel()}</a></li>
            <li class="breadcrumb-item"><a href="${page.recordPath()}">${page.name()}</a></li>
            <li class="breadcrumb-item active" aria-current="page">Images</li>
        </ol>
    </nav>
    <h1 class="h3 mb-3">Images of ${page.name()}</h1>
    @if(page.message() != null)
        <div class="alert alert-danger" role="alert" id="editorial-image-problem">${page.message()}</div>
    @endif
    <p>Every image is public for everyone who knows its address, also for readers without the publication. Use PNG, JPEG,
        or WebP files of at most 1 MiB. The favicon must be a square PNG image.</p>
    <form method="post" action="${page.recordPath()}/images" enctype="multipart/form-data">
        @if(page.chrome().csrf() != null)
            <input type="hidden" name="${page.chrome().csrf().parameterName()}" value="${page.chrome().csrf().token()}">
        @endif
        <input type="hidden" name="revision" value="${page.revision()}">
        @for(var image : page.images())
            <fieldset class="mb-4">
                <legend class="h5">${image.label()}</legend>
                @template.torg.images.imageField(view = image.view(),
                    text = de.paladinsinn.torg.core.content.image.web.ImageFieldTexts.forLocale(java.util.Locale.UK))
            </fieldset>
        @endfor
        <button id="editorial-images-save" class="btn btn-primary" type="submit">
            <i class="bi bi-save me-1" aria-hidden="true"></i>Save the images
        </button>
        <a class="btn btn-outline-secondary" href="${page.recordPath()}">Cancel</a>
    </form>
`)
