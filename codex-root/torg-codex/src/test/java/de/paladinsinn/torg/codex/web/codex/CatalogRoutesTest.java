/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.filter.ServerHttpObservationFilter;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Reader catalog routes are an allowlist registered from {@link CatalogArea} ({@link CatalogRouteRegistrar}): every
 * slug and alias is routed, unknown paths are not, and the {@code http.server.requests} metric gets bounded
 * per-category routes with the SLO buckets of the latency alerts (observability concept).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Sql(scripts = "/sql/catalog-drm-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/catalog-drm-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class CatalogRoutesTest {

    private static final Duration WARNING = Duration.ofSeconds(2);
    private static final Duration DISCORD_DEADLINE = Duration.ofSeconds(3);

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Autowired
    private MeterRegistry meterRegistry;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        Filter observation = context.getBeansOfType(FilterRegistrationBean.class).values().stream()
                .map(FilterRegistrationBean::getFilter)
                .filter(ServerHttpObservationFilter.class::isInstance)
                .findFirst()
                .orElseThrow();
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(observation).apply(springSecurity()).build();
    }

    @Test
    void everySlugAndAliasIsRoutedToTheSplitControllers() {
        Set<String> patterns = handlerMapping.getHandlerMethods().entrySet().stream()
                .filter(entry -> entry.getValue().getBeanType() == CodexCategoryController.class
                        || entry.getValue().getBeanType() == CodexEntryDetailController.class)
                .map(java.util.Map.Entry::getKey)
                .map(RequestMappingInfo::getPatternValues)
                .flatMap(Set::stream)
                .collect(Collectors.toSet());

        for (CatalogArea area : CatalogArea.values()) {
            assertThat(patterns).contains("/" + area.slug(), "/" + area.slug() + "/{identifier}");
            for (String alias : area.aliases()) {
                assertThat(patterns).contains("/" + alias, "/" + alias + "/{identifier}");
            }
        }
        assertThat(patterns).hasSize(CatalogRouteRegistrar.segments().size() * 2);
        assertThat(CatalogRouteRegistrar.segments()).containsAll(Arrays.stream(CatalogArea.values()).map(CatalogArea::slug).toList());
    }

    @Test
    void categoriesDetailsAndAliasesStillWork() throws Exception {
        mvc.perform(get("/spells")).andExpect(status().isOk()).andExpect(view().name("codex/pages/category"));
        mvc.perform(get("/spells/drm-spell-core")).andExpect(status().isOk()).andExpect(view().name("codex/pages/detail"));
        mvc.perform(get("/perk-groups").param("q", "x")).andExpect(redirectedUrl("/groups?q=x"));
        mvc.perform(get("/perk-groups/some-group")).andExpect(redirectedUrl(CatalogArea.PERK_GROUP.detailPath("some-group")));
    }

    @Test
    void unknownPathsGetTheReaderNotFoundPageOnlyForBrowsers() throws Exception {
        mvc.perform(get("/no-such-category").accept(MediaType.TEXT_HTML))
                .andExpect(status().isNotFound())
                .andExpect(view().name(CatalogPages.NOT_FOUND_VIEW))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("could not be found")));
        mvc.perform(get("/no-such-category/entry"))
                .andExpect(status().isNotFound())
                .andExpect(view().name(CatalogPages.NOT_FOUND_VIEW));
        mvc.perform(get("/no-such-category").header(HttpHeaders.ACCEPT, "application/json"))
                .andExpect(status().isNotFound())
                .andExpect(result -> assertThat(result.getModelAndView()).isNull());
        mvc.perform(get("/api/no-such-resource").accept(MediaType.TEXT_HTML))
                .andExpect(status().isNotFound())
                .andExpect(result -> assertThat(result.getModelAndView()).isNull());
        mvc.perform(get("/admin/no-such-page").accept(MediaType.TEXT_HTML))
                .andExpect(result -> assertThat(result.getModelAndView() == null
                        || !CatalogPages.NOT_FOUND_VIEW.equals(result.getModelAndView().getViewName())).isTrue());
    }

    @Test
    void requestMetricsUseBoundedCategoryRoutesWithSloBuckets() throws Exception {
        mvc.perform(get("/spells")).andExpect(status().isOk());
        mvc.perform(get("/spells/drm-spell-core")).andExpect(status().isOk());

        for (String uri : new String[]{"/spells", "/spells/{identifier}"}) {
            Timer timer = meterRegistry.get("http.server.requests").tag("uri", uri).timer();
            assertThat(timer.count()).as("requests of %s", uri).isPositive();
            assertThat(bucketBoundaries(timer)).as("SLO buckets of %s", uri).contains(seconds(WARNING), seconds(DISCORD_DEADLINE));
        }
        assertThat(meterRegistry.find("http.server.requests").timers())
                .extracting(timer -> timer.getId().getTag("uri"))
                .noneMatch(uri -> uri != null && uri.contains("(?!"));
    }

    @Test
    void discordInteractionTimerHasTheDeadlineBucket() {
        Timer timer = meterRegistry.timer("torg.codex.discord.interactions", "command", "ping", "outcome", "success");

        assertThat(bucketBoundaries(timer)).contains(seconds(DISCORD_DEADLINE));
    }

    private static Set<Double> bucketBoundaries(final Timer timer) {
        return Arrays.stream(timer.takeSnapshot().histogramCounts())
                .map(bucket -> bucket.bucket(TimeUnit.SECONDS))
                .collect(Collectors.toSet());
    }

    private static double seconds(final Duration duration) {
        return duration.toMillis() / 1000.0;
    }
}
