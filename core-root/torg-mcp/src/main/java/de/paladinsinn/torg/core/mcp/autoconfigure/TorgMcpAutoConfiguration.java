/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.autoconfigure;

import de.paladinsinn.torg.core.mcp.api.McpCallerClassifier;
import de.paladinsinn.torg.core.mcp.api.McpCallerPolicy;
import de.paladinsinn.torg.core.mcp.api.McpExceptionClassifier;
import de.paladinsinn.torg.core.mcp.security.McpCallers;
import de.paladinsinn.torg.core.mcp.security.McpOriginFilter;
import de.paladinsinn.torg.core.mcp.security.McpRateLimiter;
import de.paladinsinn.torg.core.mcp.security.McpSecurityChainSupport;
import de.paladinsinn.torg.core.mcp.tool.McpAccessRegistry;
import de.paladinsinn.torg.core.mcp.tool.McpCallerContextExtractor;
import de.paladinsinn.torg.core.mcp.tool.McpMetrics;
import de.paladinsinn.torg.core.mcp.tool.McpToolAccess;
import de.paladinsinn.torg.core.mcp.tool.McpToolBeanPostProcessor;
import de.paladinsinn.torg.core.mcp.tool.McpToolErrors;
import de.paladinsinn.torg.core.mcp.tool.McpToolGuard;
import de.paladinsinn.torg.core.mcp.tool.McpToolListFilter;
import de.paladinsinn.torg.core.mcp.tool.McpToolSpecificationPostProcessor;
import de.paladinsinn.torg.core.mcp.tool.McpToolVerifier;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Metrics;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer.StatelessSyncSpecification;
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerStatelessAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.ai.mcp.server.webmvc.autoconfigure.McpServerStatelessWebMvcAutoConfiguration;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStatelessServerTransport;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;
import tools.jackson.databind.json.JsonMapper;

/**
 * The MCP server of an application (ADR-070), opt-in with {@code torg.mcp.enabled=true}. It puts the guard in front of
 * every tool of Spring AI, hides the tools that a caller may not call, hands the caller of the filter chain to the
 * tools, checks the header {@code Origin} in the transport, opens the second URL for callers with a bearer token, and
 * provides {@link McpSecurityChainSupport}, from which the application builds the security filter chain of the server.
 */
@AutoConfiguration(after = {McpServerStatelessAutoConfiguration.class, McpServerStatelessWebMvcAutoConfiguration.class})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = TorgMcpProperties.PREFIX, name = "enabled", havingValue = "true")
@EnableConfigurationProperties(TorgMcpProperties.class)
public class TorgMcpAutoConfiguration {
    /** The option of Spring AI with the path of the URL for anonymous callers and API keys. */
    static final String MCP_ENDPOINT = "spring.ai.mcp.server.streamable-http.mcp-endpoint";
    /** The option of Spring Boot with the issuer of the bearer tokens. */
    static final String ISSUER = "spring.security.oauth2.resourceserver.jwt.issuer-uri";
    /** The option of Spring AI with the protocol of the MCP server. */
    static final String PROTOCOL = "spring.ai.mcp.server.protocol";
    /** The option of Spring AI with the type of the MCP server. */
    static final String TYPE = "spring.ai.mcp.server.type";

    /**
     * @return the access rules of the tools.
     */
    @Bean
    public McpAccessRegistry torgMcpAccessRegistry() {
        return new McpAccessRegistry();
    }

    /**
     * @param rules  the access rules, resolved at the first tool bean.
     * @param errors the mapping of the failures, resolved at the first failure.
     * @return the post processor that registers the rules and translates the exceptions of the tool beans.
     */
    @Bean
    public static McpToolBeanPostProcessor torgMcpToolBeanPostProcessor(final ObjectProvider<McpAccessRegistry> rules,
                                                                        final ObjectProvider<McpToolErrors> errors) {
        return new McpToolBeanPostProcessor(rules::getObject, errors::getObject);
    }

    /**
     * @param guard the guard, resolved at the first call.
     * @param rules the access rules, which record the guarded tools.
     * @return the post processor that puts the guard in front of the tool specifications.
     */
    @Bean
    public static McpToolSpecificationPostProcessor torgMcpToolSpecificationPostProcessor(
            final ObjectProvider<McpToolGuard> guard, final ObjectProvider<McpAccessRegistry> rules) {
        return new McpToolSpecificationPostProcessor(guard::getObject, rules::getObject);
    }

    /**
     * @param classifiers the classifiers of the application.
     * @return the resolution of the callers.
     */
    @Bean
    public McpCallers torgMcpCallers(final ObjectProvider<McpCallerClassifier> classifiers) {
        return new McpCallers(classifiers.orderedStream().toList());
    }

    /**
     * @param properties the options.
     * @param clocks     the clock of the application, if it has one.
     * @return the rate limiter.
     */
    @Bean
    public McpRateLimiter torgMcpRateLimiter(final TorgMcpProperties properties, final ObjectProvider<Clock> clocks) {
        return new McpRateLimiter(properties.getRateLimit(), clocks.getIfAvailable(Clock::systemUTC));
    }

    /**
     * @param registries the meter registry of the application, else the global registry of Micrometer.
     * @param rules      the access rules, which bound the tag {@code tool}.
     * @return the meters.
     */
    @Bean
    public McpMetrics torgMcpMetrics(final ObjectProvider<MeterRegistry> registries, final McpAccessRegistry rules) {
        return new McpMetrics(Objects.requireNonNullElse(registries.getIfAvailable(), Metrics.globalRegistry), rules);
    }

    /**
     * @param classifiers the classifiers of the application.
     * @return the mapping of the failures.
     */
    @Bean
    public McpToolErrors torgMcpToolErrors(final ObjectProvider<McpExceptionClassifier> classifiers) {
        return new McpToolErrors(classifiers.orderedStream().toList());
    }

    /**
     * @param properties the options, with the switches.
     * @param policies   the policies of the application.
     * @return the decision about the access.
     */
    @Bean
    public McpToolAccess torgMcpToolAccess(final TorgMcpProperties properties,
                                           final ObjectProvider<McpCallerPolicy> policies) {
        return new McpToolAccess(properties, policies.orderedStream().toList());
    }

    /**
     * @param rules   the access rules.
     * @param access  the decision about the access.
     * @param limiter the rate limiter.
     * @param errors  the mapping of the failures.
     * @param metrics the meters.
     * @param callers the resolution of the callers.
     * @param clocks  the clock of the application, if it has one.
     * @return the guard of the tool calls.
     */
    @Bean
    public McpToolGuard torgMcpToolGuard(final McpAccessRegistry rules, final McpToolAccess access,
                                         final McpRateLimiter limiter, final McpToolErrors errors,
                                         final McpMetrics metrics, final McpCallers callers,
                                         final ObjectProvider<Clock> clocks) {
        return new McpToolGuard(rules, access, limiter, errors, metrics, callers,
                clocks.getIfAvailable(Clock::systemUTC));
    }

    /**
     * @param rules  the access rules.
     * @param access the decision about the access.
     * @return the list filter of the tools.
     */
    @Bean
    public McpToolListFilter torgMcpToolListFilter(final McpAccessRegistry rules, final McpToolAccess access) {
        return new McpToolListFilter(rules, access);
    }

    /**
     * @param rules  the access rules and the guarded tools.
     * @param access the decision about the access.
     * @return the check of the tools at the start.
     */
    @Bean
    public McpToolVerifier torgMcpToolVerifier(final McpAccessRegistry rules, final McpToolAccess access) {
        return new McpToolVerifier(rules, access);
    }

    /**
     * @param properties the options, with the allowed origins.
     * @param callers    the resolution of the callers.
     * @return the customizer of both transports: the validator of {@code Origin} and the caller in the context.
     */
    @Bean
    public McpServerCustomizer<WebMvcStatelessServerTransport.Builder> torgMcpTransportCustomizer(
            final TorgMcpProperties properties, final McpCallers callers) {
        McpCallerContextExtractor extractor = new McpCallerContextExtractor(callers);
        return builder -> builder.securityValidator(McpOriginFilter.validator(properties.getAllowedOrigins()))
                .contextExtractor(extractor);
    }

    /**
     * @param filter the list filter of the tools.
     * @return the customizer of both servers: the list filter, and the tools in the thread of the request.
     */
    @Bean
    public McpServerCustomizer<StatelessSyncSpecification> torgMcpServerCustomizer(final McpToolListFilter filter) {
        return specification -> specification.addToolFilter(filter).immediateExecution(true);
    }

    /**
     * @param properties  the options.
     * @param environment the environment, with the path of Spring AI and the issuer of the tokens.
     * @param callers     the resolution of the callers.
     * @param limiter     the rate limiter.
     * @param metrics     the meters.
     * @return the support of the security filter chain of the MCP server.
     */
    @Bean
    public McpSecurityChainSupport torgMcpSecurityChainSupport(final TorgMcpProperties properties,
                                                               final Environment environment,
                                                               final McpCallers callers, final McpRateLimiter limiter,
                                                               final McpMetrics metrics) {
        requireStatelessSync(environment);
        return new McpSecurityChainSupport(properties, environment.getProperty(MCP_ENDPOINT, "/mcp"),
                environment.getProperty(ISSUER), callers, limiter, metrics);
    }

    /**
     * Fail fast: the guard and the second URL need the stateless, synchronous server of Spring AI, whose tools run in
     * the thread of the request with its security context.
     *
     * @param environment the environment.
     * @throws IllegalStateException if the application chose another protocol or type.
     */
    static void requireStatelessSync(final Environment environment) {
        if (!"STATELESS".equalsIgnoreCase(environment.getProperty(PROTOCOL))
                || !"SYNC".equalsIgnoreCase(environment.getProperty(TYPE))) {
            throw new IllegalStateException("torg-mcp needs " + PROTOCOL + "=STATELESS and " + TYPE + "=SYNC.");
        }
    }

    /**
     * @param properties           the options, with the path of the URL.
     * @param jsonMapper           the JSON mapper of the MCP server of Spring AI.
     * @param serverProperties     the options of the MCP server of Spring AI.
     * @param tools                the guarded tools.
     * @param transportCustomizers the customizers of the transports.
     * @param serverCustomizers    the customizers of the servers.
     * @return the second URL for callers with a bearer token.
     */
    @Bean
    @ConditionalOnProperty(prefix = TorgMcpProperties.PREFIX, name = "sso.enabled", havingValue = "true",
            matchIfMissing = true)
    public McpSsoServer torgMcpSsoServer(
            final TorgMcpProperties properties, @Qualifier("mcpServerJsonMapper") final JsonMapper jsonMapper,
            final McpServerProperties serverProperties, final ObjectProvider<List<SyncToolSpecification>> tools,
            final ObjectProvider<McpServerCustomizer<WebMvcStatelessServerTransport.Builder>> transportCustomizers,
            final ObjectProvider<McpServerCustomizer<StatelessSyncSpecification>> serverCustomizers) {
        return new McpSsoServer(properties.getSso().getEndpoint(), new JacksonMcpJsonMapper(jsonMapper),
                serverProperties, tools.stream().flatMap(List::stream).toList(),
                transportCustomizers.orderedStream().toList(), serverCustomizers.orderedStream().toList());
    }

    /**
     * @param server the second URL.
     * @return the routes of the second URL.
     */
    @Bean
    @ConditionalOnProperty(prefix = TorgMcpProperties.PREFIX, name = "sso.enabled", havingValue = "true",
            matchIfMissing = true)
    public RouterFunction<ServerResponse> torgMcpSsoRouterFunction(final McpSsoServer server) {
        return server.routerFunction();
    }
}
