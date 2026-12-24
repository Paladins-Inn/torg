<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.core.i18n.MessageLocalizer
@import de.paladinsinn.torg.dcis.notifications.ArbitrationTemplates.Created
@param Created model
@param MessageLocalizer t
# ${t.localize("notification.arbitration.created.subject", model.name())}

${t.localize("notification.arbitration.created.body", model.name(), t.localize("arbitration.role." + model.role()))}

@if(model.link() != null)
[${t.localize("notification.arbitration.link")}](${model.link().url()})
@endif
