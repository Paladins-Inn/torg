<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The error summary of a form that the server refused (concept accessability.adoc, A11Y-16): the one shared pattern
     of the DCIS forms. The summary takes the focus when the page loads (autofocus, also without JavaScript), so a
     keyboard or screen-reader user starts at the errors; the page adds "Error:" to its title (layout parameter
     failed). An entry whose field is known links to it; dcis.js moves the focus to the field when the link is used.
     Nothing is rendered without errors.

     errors   the localised messages.
     t        the texts.
     heading  the heading of the summary; null for the text form.errors.
     fields   the ids of the fields of the messages (message to id); messages without a field stay plain text.
     id       the id of the summary. --%>
@param java.util.List<String> errors
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param String heading = null
@param java.util.Map<String, String> fields = java.util.Map.of()
@param String id = "dcis-errors"

@if(!errors.isEmpty())
    <div class="alert alert-danger dcis-error-summary" role="alert" id="${id}" tabindex="-1" autofocus>
        @if(heading == null || !heading.isEmpty())
            <strong>${heading != null ? heading : t.text("form.errors")}</strong>
        @endif
        <ul class="mb-0">
            @for(var error : errors)
                @if(fields.get(error) != null)
                    <li><a class="alert-link" href="#${fields.get(error)}" data-dcis-error-field="${fields.get(error)}">${error}</a></li>
                @else
                    <li>${error}</li>
                @endif
            @endfor
        </ul>
    </div>
@endif
