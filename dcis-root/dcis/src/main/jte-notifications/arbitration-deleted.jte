<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.core.i18n.MessageLocalizer
@import de.paladinsinn.torg.dcis.notifications.ArbitrationTemplates.Deleted
@param Deleted model
@param MessageLocalizer t
# ${t.localize("notification.arbitration.deleted.subject", model.name())}

@if("judge".equals(model.role()))
${t.localize("notification.arbitration.deleted.body.judge", model.name())}
@else
${t.localize("notification.arbitration.deleted.body", model.name(), t.localize("arbitration.role." + model.role()))}
@endif
