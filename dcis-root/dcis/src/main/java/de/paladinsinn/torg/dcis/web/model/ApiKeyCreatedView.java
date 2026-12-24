/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The page that shows a new API key once (ADR-061). The DCIS stores only the hash of the key; after this page, nobody
 * can read the key again.
 *
 * @param frame       the layout data.
 * @param secret      the whole key in plain text.
 * @param prefix      the non-secret prefix of the key.
 * @param description what the owner uses the key for.
 * @param roles       the localized roles of the key.
 * @param expires     when the key expires.
 * @param header      the name of the HTTP header that carries the key.
 * @param backUrl     the API keys tab of the profile.
 */
public record ApiKeyCreatedView(
        Frame frame, String secret, String prefix, String description, String roles, String expires, String header,
        String backUrl) {
    @Override
    public String toString() {
        return "ApiKeyCreatedView[prefix=" + prefix + ", secret=REDACTED]";
    }
}
