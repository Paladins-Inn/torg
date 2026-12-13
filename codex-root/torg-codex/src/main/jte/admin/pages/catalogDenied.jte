@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Chrome page

@template.admin.layout.page(title = page.title(), csrf = page.csrf(), toastRegion = page.toasts(), editor = page.editor(), areas = page.areas(), content = @`
    <div class="alert alert-warning" role="alert">
        Your editorial permissions do not allow this operation.
        <a class="alert-link" href="/admin">Back to the catalog</a>
    </div>
`)
