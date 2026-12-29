<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The choice of the factions on one side of the campaign (ADR-062). --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param de.paladinsinn.torg.dcis.web.model.FormErrors fieldErrors
@param String id
@param String name
@param String legend
@param java.util.List<de.paladinsinn.torg.dcis.web.model.Option> options

<fieldset class="mb-3" id="${id}" aria-describedby="${fieldErrors.describedBy(id, null)}">
    <legend class="form-label fs-6">${legend}</legend>
    @for(var option : options)
        <div class="form-check form-check-inline">
            <input class="form-check-input${fieldErrors.css(id)}" id="${id}-${option.value()}" name="${name}" type="checkbox" value="${option.value()}" checked="${option.selected()}"
                   aria-invalid="${fieldErrors.invalid(id)}" aria-describedby="${fieldErrors.describedBy(id, null)}">
            <label class="form-check-label" for="${id}-${option.value()}">${option.label()}</label>
        </div>
    @endfor
    @template.dcis.fragments.fieldError(errors = fieldErrors, id = id, group = true)
</fieldset>
