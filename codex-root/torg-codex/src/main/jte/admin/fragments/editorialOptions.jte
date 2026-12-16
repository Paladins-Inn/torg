<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Options options

<select hidden data-options data-next-offset="${options.nextOffset()}">
    @for(var option : options.options())
        <option value="${option.value()}">${option.label()}</option>
    @endfor
</select>
