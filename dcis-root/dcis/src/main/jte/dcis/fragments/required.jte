<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The visible mark of a required field inside its label (concept accessability.adoc, A11Y-16), for example
     "(required)". The field keeps its attribute required, which screen readers announce, so the mark is hidden from
     them and not read twice. --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

<span class="dcis-required" aria-hidden="true">(${t.text("form.required")})</span>
