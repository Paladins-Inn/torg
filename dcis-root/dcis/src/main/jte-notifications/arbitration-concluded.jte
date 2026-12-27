<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.core.i18n.MessageLocalizer
@import de.paladinsinn.torg.dcis.notifications.ArbitrationTemplates.Concluded
@param Concluded model
@param MessageLocalizer t
# ${t.localize("notification.arbitration.concluded.subject", model.name())}

@if("judge".equals(model.role()))
${t.localize("notification.arbitration.concluded.body.judge", model.name())}
@else
${t.localize("notification.arbitration.concluded.body", model.name(), t.localize("arbitration.role." + model.role()))}
@endif

@if(model.link() != null)
[${t.localize("notification.arbitration.link")}](${model.link().url()})
@endif
