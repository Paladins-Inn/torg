/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.WorkListTab;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceKind;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/** The parameters of the work list: known values only, and an address that holds all of them (ADR-065). */
class WorkListQueryTest {
    private static WorkListQuery query(final String... parameters) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        for (int index = 0; index < parameters.length; index += 2) {
            request.setParameter(parameters[index], parameters[index + 1]);
        }
        return WorkListQuery.of(request);
    }

    @Test
    void theAddressHoldsEveryParameter() {
        WorkListQuery query = query("faction", "syn", "state", "DRAFT", "kind", "mission", "notice", "true", "size", "ALL",
                "page", "3");

        assertThat(query.url("/editor"))
                .isEqualTo("/editor?faction=syn&state=DRAFT&kind=mission&notice=true&size=all&page=3");
        assertThat(query.inTab(WorkListTab.PUBLISHED).url("/editor"))
                .isEqualTo("/editor?faction=syn&tab=published&kind=mission&notice=true&size=all&page=1");
        assertThat(query.filter().states()).containsExactly(ArticleState.DRAFT);
        assertThat(query.filter().kind()).isEqualTo(SourceKind.MISSION);
    }

    @Test
    void unknownValuesCountAsNone() {
        WorkListQuery query = query("tab", "x", "state", "RELEASED", "kind", "x", "notice", "yes", "size", "7", "page", "x");

        assertThat(query).isEqualTo(new WorkListQuery(null, WorkListTab.UNPUBLISHED, null, null, false, null, 1));
        assertThat(query.url("/editor")).isEqualTo("/editor?page=1");
        assertThat(query("tab", "published", "state", "DRAFT").state()).isNull();
    }
}
