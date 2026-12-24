<#--
  Copyright Red Hat, Inc. and/or its affiliates and other contributors (Keycloak)
  SPDX-License-Identifier: Apache-2.0
  Based on theme/base/email/html/template.ftl of Keycloak 26.6.4; changed for the design of the Torg Codex and DCIS
  (ADR-063): a dark band with the name of the realm and the message on a parchment surface. Email clients ignore
  external style sheets, so all styles are inline; the email loads no image.
-->
<#macro emailLayout>
<html lang="${locale.language}" dir="${(ltr)?then('ltr','rtl')}">
<head>
    <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <style>
        a { color: #6e2d0c; }
        a:hover { color: #4d1f08; }
    </style>
</head>
<body style="margin: 0; padding: 0; background-color: #141d24;">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"
       style="background-color: #141d24; padding: 24px 12px;">
    <tr>
        <td align="center">
            <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"
                   style="max-width: 600px; border-collapse: collapse;">
                <tr>
                    <td style="background-color: #0a0d12; border-bottom: 3px solid #c99a3e; padding: 16px 24px;
                               color: #e8c06a; font-family: Georgia, 'Palatino Linotype', serif; font-size: 20px;
                               font-weight: bold; letter-spacing: 0.08em;">
                        ${realmName}
                    </td>
                </tr>
                <tr>
                    <td style="background-color: #efe7d4; padding: 24px; color: #231c10;
                               font-family: Georgia, 'Palatino Linotype', serif; font-size: 16px; line-height: 1.5;">
                        <#nested>
                    </td>
                </tr>
            </table>
        </td>
    </tr>
</table>
</body>
</html>
</#macro>
