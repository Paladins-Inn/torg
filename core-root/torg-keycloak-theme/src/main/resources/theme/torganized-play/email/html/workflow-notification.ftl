<#--
  Copyright Red Hat, Inc. and/or its affiliates and other contributors (Keycloak)
  SPDX-License-Identifier: Apache-2.0
  Copied unchanged from theme/base/email/html/workflow-notification.ftl of Keycloak 26.6.4 (ADR-063).
-->
<#import "template.ftl" as layout>
<@layout.emailLayout>
<h2>${kcSanitize(msg(subjectKey, daysRemaining, reason))?no_esc}</h2>

<#if messageKey == "customMessage">
    <p>${kcSanitize(customMessage)?no_esc}</p>
<#else>
    <p>Dear ${user.firstName!user.username},</p>

    <p>${kcSanitize(msg(messageKey, daysRemaining, reason))?no_esc}</p>

    <#if daysRemaining gt 0>
        <p><strong>Time remaining: ${daysRemaining} day<#if daysRemaining != 1>s</#if></strong></p>
    </#if>

    <p>If you have questions, please contact your ${realmName} administrator.</p>

    <p>
        Best regards,<br>
        ${realmName} Administration
    </p>
</#if>

</@layout.emailLayout>