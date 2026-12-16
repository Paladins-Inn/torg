<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Input input
@param String name
@param String describedBy

<select class="form-select${input.invalid() ? " is-invalid" : ""}" id="${input.id()}" name="${name}"
        multiple="${input.multiple()}" aria-describedby="${describedBy}" data-tom-select
        data-options-url="${input.remote()}" data-locked="${input.locked().isEmpty() ? null : String.join(" ", input.locked())}"
        data-creatable="${input.creatable() ? "true" : null}">
    @if(!input.multiple())
        <option value="">—</option>
    @endif
    @for(var option : input.options())
        <option value="${option.value()}" selected="${option.checked()}">${option.label()}</option>
    @endfor
</select>
