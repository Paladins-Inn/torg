<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.PreviewWindow page

@template.admin.layout.page(title = page.chrome().title(), csrf = page.chrome().csrf(), editor = page.chrome().editor(), navigation = false,
scripts = @`
    <script src="/themes/admin/editorial-preview-window.js"></script>
`, content = @`
    <p class="small text-muted" id="editorial-preview-window-help">
        Preview of the draft in the editor window. Use Preview or Open preview in window there to refresh it; the
        ownership switches below update both previews while the editor window is open.
    </p>
    <div id="editorial-preview" aria-live="polite" data-preview-window-content>
        @template.admin.fragments.editorialPreview(preview = page.preview())
    </div>
`)
