<#--
  Copyright Red Hat, Inc. and/or its affiliates and other contributors (Keycloak)
  SPDX-License-Identifier: Apache-2.0
  Copied unchanged from theme/base/email/html/event-user_disabled_by_temporary_lockout.ftl of Keycloak 26.6.4 (ADR-063).
-->
<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("eventUserDisabledByTemporaryLockoutHtml", event.date))?no_esc}
</@layout.emailLayout>
