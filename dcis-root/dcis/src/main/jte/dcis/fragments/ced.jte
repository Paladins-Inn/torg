<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The Core Earth Date (CED) of a data object (ADR-062): first and prominent, the real date below it, smaller and with its
     label. The one place for tiles, lists, detail pages, and forms.
     mode "tile": the CED and the real date of a tile, a row of a list, or a cell of a table.
     mode "facts": the entry of the CED in the list of facts of a detail page; the real dates follow as entries of their own.
     mode "field": the date field of a form; its value is a day of the game world, so no time zone applies. --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param String ced
@param String mode = "tile"
@param String label = null
@param String date = null
@param String term = "col-sm-3"
@param String description = "col-sm-9"
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors = null

@if("field".equals(mode))
    <div class="mb-3">
        <label class="form-label fw-semibold" for="f-ced">${t.text("campaign.ced")}</label>
        <input class="form-control w-auto${fieldErrors.css("f-ced")}" id="f-ced" name="ced" type="date" value="${ced}"
               aria-invalid="${fieldErrors.invalid("f-ced")}" aria-describedby="${fieldErrors.describedBy("f-ced", "f-ced-hint")}">
        @template.dcis.fragments.fieldError(errors = fieldErrors, id = "f-ced")
        <div class="form-text" id="f-ced-hint">${t.text("ced.hint")}</div>
    </div>
@elseif("facts".equals(mode))
    @if(ced != null)
        <dt class="${term}">${t.text("campaign.ced")}</dt><dd class="${description} dcis-ced fs-5 fw-semibold">${ced}</dd>
    @endif
@else
    @if(ced != null)
        <div class="dcis-ced fw-semibold"><abbr title="${t.text("campaign.ced")}">${t.text("ced.short")}</abbr> ${ced}</div>
    @endif
    @if(date != null)
        <div class="small text-muted">@if(label != null)${label}: @endif${date}</div>
    @endif
@endif
