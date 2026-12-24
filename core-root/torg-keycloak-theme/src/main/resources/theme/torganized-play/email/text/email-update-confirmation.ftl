<#ftl output_format="plainText">
<#--
  Copyright Red Hat, Inc. and/or its affiliates and other contributors (Keycloak)
  SPDX-License-Identifier: Apache-2.0
  Copied unchanged from theme/base/email/text/email-update-confirmation.ftl of Keycloak 26.6.4 (ADR-063).
-->
${msg("emailUpdateConfirmationBody",link, newEmail, realmName, linkExpirationFormatter(linkExpiration))}
