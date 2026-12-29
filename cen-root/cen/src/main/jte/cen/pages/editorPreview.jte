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
    <div class="cen-sections">
        <section class="cen-lead" aria-labelledby="cen-preview-lead">
            <h2 id="cen-preview-lead" class="cen-section-title">${t.text("editor.preview.lead")}</h2>
            @template.cen.fragments.teaser(t = t, teaser = page.teaser(), variant = "cen-teaser-lead")
        </section>
        <section class="cen-section" aria-labelledby="cen-preview-row">
            <h2 id="cen-preview-row" class="cen-section-title">${t.text("editor.preview.row")}</h2>
            <ul class="cen-row">
                <li>@template.cen.fragments.teaser(t = t, teaser = page.teaser(), variant = "cen-teaser-row")</li>
            </ul>
        </section>
        <section class="cen-section" aria-labelledby="cen-preview-section">
            <h2 id="cen-preview-section" class="cen-section-title">${t.text("editor.preview.section")}</h2>
            <ul class="cen-tiles">
                <li>@template.cen.fragments.teaser(t = t, teaser = page.teaser())</li>
            </ul>
        </section>
    </div>
`)
