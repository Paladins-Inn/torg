<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A stored variant to read and copy beside the form (ADR-065): after a concurrent change, or the English variant
     beside a translation. The text areas are read-only and have no name, so the form does not send them.

     t       the texts of the page.
     prefix  the prefix of the ids.
     stored  the stored variant. --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param String prefix
@param de.paladinsinn.torg.cen.web.editor.EditArticlePage.StoredText stored

<div class="cen-stored-text">
    <label class="form-label" for="${prefix}-title">${t.text("editor.field.title")}</label>
    <input class="form-control mb-2" type="text" id="${prefix}-title" value="${stored.title()}" lang="${stored.language()}" readonly>
    <label class="form-label" for="${prefix}-teaser">${t.text("editor.field.teaser")}</label>
    <textarea class="form-control font-monospace mb-2" id="${prefix}-teaser" rows="3" lang="${stored.language()}" readonly>
${stored.teaser()}</textarea>
    <label class="form-label" for="${prefix}-text">${t.text("editor.field.text")}</label>
    <textarea class="form-control font-monospace" id="${prefix}-text" rows="8" lang="${stored.language()}" readonly>
${stored.text()}</textarea>
</div>
