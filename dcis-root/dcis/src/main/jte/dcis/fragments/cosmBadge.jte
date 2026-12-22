<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A cosm as badge with logo and colour. The logo is a decorative CSS background; the name stays visible as text. --%>
@param de.paladinsinn.torg.dcis.web.model.CosmBadge cosm

<span class="${cosm.cssClass()}">${cosm.label()}</span>
