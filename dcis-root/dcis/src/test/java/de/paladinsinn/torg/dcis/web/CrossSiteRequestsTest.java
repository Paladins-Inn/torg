/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Requests of other sites are detected by the fetch metadata or the origin; requests without both are allowed.
 */
class CrossSiteRequestsTest {
    private static MockHttpServletRequest request(final String site, final String origin) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/faction");
        request.setServerName("dcis.example.org");
        if (site != null) {
            request.addHeader(CrossSiteRequests.SEC_FETCH_SITE, site);
        }
        if (origin != null) {
            request.addHeader(HttpHeaders.ORIGIN, origin);
        }
        return request;
    }

    @Test
    void requestsWithoutFetchMetadataAndOriginAreAllowed() {
        assertThat(CrossSiteRequests.isCrossSite(request(null, null))).isFalse();
    }

    @Test
    void theFetchMetadataOfTheBrowserDecidesFirst() {
        assertThat(CrossSiteRequests.isCrossSite(request("cross-site", null))).isTrue();
        assertThat(CrossSiteRequests.isCrossSite(request("Cross-Site", "https://dcis.example.org"))).isTrue();
        assertThat(CrossSiteRequests.isCrossSite(request("same-origin", null))).isFalse();
        assertThat(CrossSiteRequests.isCrossSite(request("none", null))).isFalse();
        // a sibling site still has to name the host of the request
        assertThat(CrossSiteRequests.isCrossSite(request("same-site", "https://other.example.org"))).isTrue();
    }

    @Test
    void theOriginMustNameTheHostOfTheRequest() {
        assertThat(CrossSiteRequests.isCrossSite(request(null, "https://dcis.example.org"))).isFalse();
        assertThat(CrossSiteRequests.isCrossSite(request(null, "http://DCIS.example.org:8080"))).isFalse();
        assertThat(CrossSiteRequests.isCrossSite(request(null, "https://evil.example"))).isTrue();
        // opaque and malformed origins are never the host of the request
        assertThat(CrossSiteRequests.isCrossSite(request(null, "null"))).isTrue();
        assertThat(CrossSiteRequests.isCrossSite(request(null, "https://bad host"))).isTrue();
    }
}
