<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The values of a field (torg/history/changes.jte): one text, a list, or the word for an empty field. --%>
@param java.util.List<String> values
@param String empty

@if(values.isEmpty())<span class="text-body-secondary fst-italic">${empty}</span>@elseif(values.size() == 1)<span class="torg-history-value">${values.getFirst()}</span>@else<ul class="mb-0 ps-3">@for(var value : values)<li class="torg-history-value">${value}</li>@endfor</ul>@endif
