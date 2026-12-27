<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The preview of an unsaved article (ADR-065): the detail page and the three kinds of teasers, rendered with the
     fragments and the models of the public pages, so the editor sees what readers will see. --%>
@param de.paladinsinn.torg.cen.web.editor.PreviewPage page

!{var frame = page.article().frame();}
!{var t = frame.t();}
@template.cen.layout.page(frame = frame, head = @`<meta name="robots" content="noindex">`, content = @`
    <p class="cen-info">${t.text("editor.preview.note")}</p>
    @template.cen.fragments.articleBody(page = page.article())
    <section class="cen-lead" aria-labelledby="cen-preview-lead">
        <h2 id="cen-preview-lead" class="cen-section-title">${t.text("editor.preview.lead")}</h2>
        @template.cen.fragments.teaser(teaser = page.teaser(), variant = "cen-teaser-lead", image = true)
    </section>
    <div class="cen-sections">
        <section class="cen-section" aria-labelledby="cen-preview-row">
            <h2 id="cen-preview-row" class="cen-section-title">${t.text("editor.preview.row")}</h2>
            @template.cen.fragments.teaser(teaser = page.teaser(), variant = "cen-teaser-row", image = true)
        </section>
        <section class="cen-section" aria-labelledby="cen-preview-section">
            <h2 id="cen-preview-section" class="cen-section-title">${t.text("editor.preview.section")}</h2>
            @template.cen.fragments.teaser(teaser = page.teaser())
        </section>
    </div>
`)
