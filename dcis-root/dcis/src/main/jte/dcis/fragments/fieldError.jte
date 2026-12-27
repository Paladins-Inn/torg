<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The error text at a field of a refused form (concept accessability.adoc, A11Y-16); nothing for a valid field. The
     field names it with aria-describedby (FormErrors.describedBy).

     errors  the errors of the form.
     id      the id of the field.
     group   whether the field is a group, for example a fieldset with check boxes: its text follows no single input. --%>
@param de.paladinsinn.torg.dcis.web.model.FormErrors errors
@param String id
@param boolean group = false

@if(errors.errorText(id) != null)
    <div class="${group ? "dcis-field-error mt-1" : "invalid-feedback"}" id="${id}-error">@if(group)<i class="bi bi-exclamation-octagon-fill me-1" aria-hidden="true"></i>@endif${errors.errorText(id)}</div>
@endif
