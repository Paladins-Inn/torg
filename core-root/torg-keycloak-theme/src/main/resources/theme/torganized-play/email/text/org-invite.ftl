<#ftl output_format="plainText">
<#--
  Copyright Red Hat, Inc. and/or its affiliates and other contributors (Keycloak)
  SPDX-License-Identifier: Apache-2.0
  Copied unchanged from theme/base/email/text/org-invite.ftl of Keycloak 26.6.4 (ADR-063).
-->

<#if firstName?? && lastName??>
    ${kcSanitize(msg("orgInviteBodyPersonalized", link, linkExpiration, realmName, organization.name, linkExpirationFormatter(linkExpiration), firstName, lastName))}
<#else>
    ${kcSanitize(msg("orgInviteBody", link, linkExpiration, realmName, organization.name, linkExpirationFormatter(linkExpiration)))}
</#if>

