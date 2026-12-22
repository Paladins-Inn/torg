<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The brand: the cosm logo of the selected faction (decorative) and the system name as text. --%>
@param de.paladinsinn.torg.dcis.web.model.Brand brand
@param String cssClass
@param String url

<a class="${cssClass}" href="${url}">
    @if(brand.logoUrl() != null)<img class="dcis-brand-logo" src="${brand.logoUrl()}" alt="" aria-hidden="true" width="28" height="28">@endif
    <span class="dcis-brand-name">${brand.name()}</span>
</a>
