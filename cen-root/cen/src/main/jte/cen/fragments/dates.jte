<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The dates of a teaser or an article (ADR-065): first and prominent the Core Earth Date (CED), the day of the game world,
     then the real date of the release with its label. A missing date is not shown.

     t        the texts of the page.
     ced      the CED in the language of the reader, or null.
     cedIso   the CED as yyyy-MM-dd, or null.
     date     the release date in the zone and language of the reader, or null.
     dateIso  the release time as ISO 8601, or null. --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param String ced
@param String cedIso
@param String date
@param String dateIso

@if(ced != null)
    <span class="cen-ced"><abbr title="${t.text("ced.name")}">${t.text("ced.short")}</abbr> <time datetime="${cedIso}">${ced}</time></span>
@endif
@if(date != null)
    <span>${t.text("ced.published")} <time datetime="${dateIso}">${date}</time></span>
@endif
