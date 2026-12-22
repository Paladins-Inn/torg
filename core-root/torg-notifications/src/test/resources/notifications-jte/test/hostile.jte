<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.core.notifications.templates.TestModels.Hostile
@import de.paladinsinn.torg.core.i18n.MessageLocalizer
@param Hostile model
@param MessageLocalizer t
# ${model.text()}

${model.text()}

${t.localize("welcome.greeting", model.text())}

$unsafe{model.text()}

${model.level()} ${model.count()} ${model.big()} ${model.ratio()} ${model.small()} ${model.flag()} ${model.letter()} ${model.tiny()} ${model.single()} ${model.boxed()}
