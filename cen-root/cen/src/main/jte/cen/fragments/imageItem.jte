<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- An image of the article on the editing page (ADR-042, ADR-065): its preview with the focal point or frame, the
     choice as title image, the insertion into the text with an alternative text, and the removal. The number names the
     controls of the image. An image that was dropped into the text comes as this fragment with the new state of the
     article. --%>
@param de.paladinsinn.torg.cen.web.editor.EditArticlePage.ImageItem item

!{var t = item.t();}
!{var id = "f-image-" + item.number();}
<li class="cen-image-item" id="cen-image-${item.number()}" data-cen-image="${item.id()}" data-cen-state="${item.state().name()}">
    <h3 class="cen-image-name" tabindex="-1">${t.text("editor.image.name", item.number())}</h3>
    @template.torg.images.imageField(view = item.field(),
        text = de.paladinsinn.torg.core.content.image.web.ImageFieldTexts.forLocale(t.locale()))
    <div class="form-check mb-2">
        <input class="form-check-input" type="radio" name="titleImage" id="${id}-title" value="${item.id()}" checked="${item.title()}">
        <label class="form-check-label" for="${id}-title">${t.text("editor.image.title", item.number())}</label>
    </div>
    <div class="cen-image-insert" data-cen-image-insert hidden>
        <label class="form-label" for="${id}-insert-alt">${t.text("editor.image.insert-alt", item.number())}</label>
        <input class="form-control mb-2" type="text" id="${id}-insert-alt" maxlength="250" aria-describedby="cen-insert-alt-help">
        <button type="button" class="btn btn-sm cen-button" data-cen-insert-image="${item.reference()}"><i class="bi bi-image me-1" aria-hidden="true"></i>${t.text("editor.image.insert", item.number())}</button>
    </div>
    <p class="form-text mb-2">${t.text("editor.image.code")} <code class="cen-code">![…](${item.reference()})</code></p>
    <button type="submit" class="btn btn-sm cen-button-danger" formaction="${item.path()}/images/${item.id()}/remove"><i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("editor.image.remove", item.number())}</button>
</li>
