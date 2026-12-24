<#--
  Copyright Red Hat, Inc. and/or its affiliates and other contributors (Keycloak)
  SPDX-License-Identifier: Apache-2.0
  Copied unchanged from theme/base/email/text/workflow-notification.ftl of Keycloak 26.6.4 (ADR-063).
-->
${kcSanitize(msg(subjectKey, daysRemaining, reason))?no_esc}

<#if messageKey == "customMessage">
${kcSanitize(customMessage)?no_esc}
<#else>
Dear ${user.firstName!user.username},

${kcSanitize(msg(messageKey, daysRemaining, reason))?no_esc}

<#if daysRemaining gt 0>
    Time remaining: ${daysRemaining} day<#if daysRemaining != 1>s</#if>
</#if>

If you have questions, please contact your ${realmName} administrator.

Best regards,
${realmName} Administration
</#if>