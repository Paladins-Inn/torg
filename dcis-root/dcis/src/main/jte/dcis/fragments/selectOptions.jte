<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The options of a select that HTMX reloads, for example the missions of a briefing at its date. --%>
@param java.util.List<de.paladinsinn.torg.dcis.web.model.Option> options

@for(var option : options)
    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
@endfor
