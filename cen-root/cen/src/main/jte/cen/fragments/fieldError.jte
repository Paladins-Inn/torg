<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The error of a field of the editing page; the field names it in aria-describedby.

     id     the id of the field.
     error  the text; null for none. --%>
@param String id
@param String error

@if(error != null)
    <div class="cen-field-error" id="${id}-error">${error}</div>
@endif
