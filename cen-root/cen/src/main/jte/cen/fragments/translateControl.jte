<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The translation of one field with the AI service (ADR-071): the choice of one other language or of all others, and the
     button that sends the whole form, so the unsaved text of the field is the source. Without JavaScript it works the
     same. The errors of the translation stand below it. --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param de.paladinsinn.torg.cen.web.editor.EditArticlePage page
@param String field

@if(page.assist().available())
    <div class="cen-translate" id="f-translate-${field}" tabindex="-1" role="group" aria-label="${t.text("editor.ai.translate.group", t.text("editor.ai.field." + field))}">
        <label class="form-label visually-hidden" for="f-translate-to-${field}">${t.text("editor.ai.translate.to")}</label>
        <select class="form-select form-select-sm" id="f-translate-to-${field}" name="translate-to-${field}">
            @for(var target : page.assist().targets())
                <option value="${target.value()}">${target.label()}</option>
            @endfor
        </select>
        <button type="submit" class="btn btn-sm cen-button" name="translate" value="${field}" formaction="${page.path()}/translate"><i class="bi bi-translate me-1" aria-hidden="true"></i>${t.text("editor.ai.translate", t.text("editor.ai.field." + field))}</button>
    </div>
    @template.cen.fragments.fieldError(id = "f-translate-" + field, error = page.error("f-translate-" + field))
@endif
