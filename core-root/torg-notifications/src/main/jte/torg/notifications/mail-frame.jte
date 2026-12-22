<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- HTML frame of the notification emails (ADR-055): language, header with the sender, the sanitised body, and an
     optional footer. Layout tables carry role="presentation"; the styles are inline, so no CSS inliner is needed. --%>
@param de.paladinsinn.torg.core.notifications.templates.MailFrame frame
<!DOCTYPE html>
<html lang="${frame.lang()}" dir="${frame.dir()}">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${frame.title()}</title>
</head>
<body style="margin:0;padding:0;background-color:#f4f4f4;color:#1a1a1a;font-family:Arial,Helvetica,sans-serif;font-size:16px;line-height:1.5;">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="background-color:#f4f4f4;">
<tr><td align="center" style="padding:24px 12px;">
<table role="presentation" width="600" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;width:100%;background-color:#ffffff;border-top:6px solid ${frame.accentColour()};">
<tr><td style="padding:16px 24px;color:#1a1a1a;font-size:20px;font-weight:bold;">${frame.brandName()}</td></tr>
<tr><td style="padding:0 24px 24px 24px;">$unsafe{frame.body()}</td></tr>
@if(frame.footer() != null)
<tr><td style="padding:16px 24px;border-top:1px solid #d0d0d0;color:#4a4a4a;font-size:13px;">${frame.footer()}</td></tr>
@endif
</table>
</td></tr>
</table>
</body>
</html>
