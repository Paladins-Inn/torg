/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpCallerKind;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.mcp.autoconfigure.TorgMcpProperties;
import de.paladinsinn.torg.core.mcp.security.McpCallers;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.function.ServerRequest;

class McpToolRegistrationTest {
    /** Tools with right and wrong rules. */
    public static class Tools {
        @McpTool(name = "read", annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false,
                openWorldHint = false))
        @McpAccess
        public String read() {
            return "read";
        }

        @McpTool(annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                openWorldHint = true))
        @McpAccess(value = McpAudience.PROFILE, write = true, openWorld = true)
        public String write() {
            throw new IllegalStateException("protected");
        }

        @McpTool(name = "checked", annotations = @McpTool.McpAnnotations(readOnlyHint = true,
                destructiveHint = false, openWorldHint = false))
        @McpAccess
        public String checked() throws IOException {
            throw new IOException("protected");
        }

        @McpTool(name = "protocol", annotations = @McpTool.McpAnnotations(readOnlyHint = true,
                destructiveHint = false, openWorldHint = false))
        @McpAccess
        public String protocol() {
            throw McpToolException.notFound();
        }

        @McpTool(name = "unguarded")
        public String unguarded() {
            return "";
        }

        @McpTool(name = "readWritable", annotations = @McpTool.McpAnnotations(readOnlyHint = false,
                destructiveHint = false, openWorldHint = false))
        @McpAccess
        public String readWritable() {
            return "";
        }

        @McpTool(name = "readDestructive", annotations = @McpTool.McpAnnotations(readOnlyHint = true,
                destructiveHint = true, openWorldHint = false))
        @McpAccess
        public String readDestructive() {
            return "";
        }

        @McpTool(name = "writeReadOnly", annotations = @McpTool.McpAnnotations(readOnlyHint = true,
                destructiveHint = false, openWorldHint = false))
        @McpAccess(write = true)
        public String writeReadOnly() {
            return "";
        }

        @McpTool(name = "confirmNotDestructive", annotations = @McpTool.McpAnnotations(readOnlyHint = false,
                destructiveHint = false, openWorldHint = false))
        @McpAccess(write = true, confirm = "id")
        public String confirmNotDestructive() {
            return "";
        }

        @McpTool(name = "openWorld", annotations = @McpTool.McpAnnotations(readOnlyHint = true,
                destructiveHint = false, openWorldHint = true))
        @McpAccess
        public String openWorld() {
            return "";
        }

        /** A method without a tool. */
        public void other() {
            // nothing
        }
    }

    private static Method method(final String name) throws NoSuchMethodException {
        return Tools.class.getMethod(name);
    }

    @Test
    void theRulesMustMatchTheHints() throws Exception {
        assertThat(McpToolBeanPostProcessor.rule(method("read")).tool()).isEqualTo("read");
        assertThat(McpToolBeanPostProcessor.rule(method("write")).tool()).isEqualTo("write");
        assertThatThrownBy(() -> McpToolBeanPostProcessor.rule(method("unguarded")))
                .hasMessageContaining("no @McpAccess");
        for (String wrong : List.of("readWritable", "readDestructive", "writeReadOnly", "confirmNotDestructive",
                "openWorld")) {
            assertThatThrownBy(() -> McpToolBeanPostProcessor.rule(method(wrong))).hasMessageContaining("contradict");
        }
    }

    /** Tools with valid rules only. */
    public static class ValidTools {
        private final Tools tools = new Tools();

        @McpTool(name = "read", annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false,
                openWorldHint = false))
        @McpAccess
        public String read() {
            return tools.read();
        }

        @McpTool(name = "write", annotations = @McpTool.McpAnnotations(readOnlyHint = false,
                destructiveHint = false, openWorldHint = true))
        @McpAccess(value = McpAudience.PROFILE, write = true, openWorld = true)
        public String write() {
            return tools.write();
        }

        @McpTool(name = "checked", annotations = @McpTool.McpAnnotations(readOnlyHint = true,
                destructiveHint = false, openWorldHint = false))
        @McpAccess
        public String checked() throws IOException {
            return tools.checked();
        }

        @McpTool(name = "protocol", annotations = @McpTool.McpAnnotations(readOnlyHint = true,
                destructiveHint = false, openWorldHint = false))
        @McpAccess
        public String protocol() {
            return tools.protocol();
        }
    }

    @Test
    void thePostProcessorRegistersTheRulesAndTranslatesTheExceptions() {
        McpAccessRegistry rules = new McpAccessRegistry();
        McpToolErrors errors = new McpToolErrors(List.of());
        McpToolBeanPostProcessor processor = new McpToolBeanPostProcessor(() -> rules, () -> errors);

        Object plain = new Object();
        assertThat(processor.postProcessAfterInitialization(plain, "plain")).isSameAs(plain);
        ValidTools proxy = (ValidTools) processor.postProcessAfterInitialization(new ValidTools(), "tools");

        assertThat(rules.find("read")).isPresent();
        assertThat(rules.find("write")).isPresent();
        assertThat(proxy.read()).isEqualTo("read");
        assertThatThrownBy(proxy::write).isInstanceOf(McpToolException.class).hasMessage("error");
        assertThatThrownBy(proxy::checked).isInstanceOf(McpToolException.class).hasMessage("error");
        assertThatThrownBy(proxy::protocol).isInstanceOf(McpError.class).hasMessage("not_found");
    }

    private static McpSchema.Tool tool(final String name, final Map<String, Object> properties) {
        return McpSchema.Tool.builder(name, Map.of("type", "object", "properties", properties)).build();
    }

    @Test
    void theSpecificationsAreGuardedOnce() {
        McpAccessRegistry rules = new McpAccessRegistry();
        McpToolGuard guard = new McpToolGuard(rules, new McpToolAccess(new TorgMcpProperties(), List.of()), null,
                new McpToolErrors(List.of()), new McpMetrics(new io.micrometer.core.instrument.simple
                .SimpleMeterRegistry(), rules), new McpCallers(List.of()), java.time.Clock.systemUTC());
        McpToolSpecificationPostProcessor processor = new McpToolSpecificationPostProcessor(() -> guard, () -> rules);
        SyncToolSpecification specification = new SyncToolSpecification(tool("read", Map.of()),
                (context, request) -> CallToolResult.builder().addTextContent("ran").build());
        rules.register(new McpAccessRule("read", McpAudience.PUBLIC, List.of(), List.of(), false, "", "", false));

        SyncToolSpecification single = (SyncToolSpecification) processor.postProcessAfterInitialization(
                specification, "single");
        @SuppressWarnings("unchecked")
        List<SyncToolSpecification> list = (List<SyncToolSpecification>) processor.postProcessAfterInitialization(
                List.of(specification), "list");

        assertThat(single.callHandler()).isInstanceOf(McpToolSpecificationPostProcessor.GuardedHandler.class);
        assertThat(list).singleElement().satisfies(guarded -> assertThat(guarded.callHandler())
                .isInstanceOf(McpToolSpecificationPostProcessor.GuardedHandler.class));
        assertThat(processor.guarded(single)).isSameAs(single);
        assertThat(single.callHandler().apply(McpTransportContext.EMPTY,
                new McpSchema.CallToolRequest("read", Map.of(), null)).isError()).isNotEqualTo(Boolean.TRUE);
        assertThat(rules.guardedTools()).extracting(McpSchema.Tool::name).containsExactly("read");
        List<Object> others = List.of("text");
        assertThat(processor.postProcessAfterInitialization(others, "others")).isSameAs(others);
        assertThat(processor.postProcessAfterInitialization(List.of(), "empty")).isEqualTo(List.of());
        assertThat(processor.postProcessAfterInitialization("text", "text")).isEqualTo("text");
    }

    @Test
    void theVerifierRefusesBrokenTools() {
        McpAccessRegistry rules = new McpAccessRegistry();
        McpToolAccess access = new McpToolAccess(new TorgMcpProperties(), List.of());
        McpToolVerifier verifier = new McpToolVerifier(rules, access);
        rules.register(new McpAccessRule("policy", McpAudience.PUBLIC, List.of(), List.of("missing"), false, "", "",
                false));
        rules.register(new McpAccessRule("delete", McpAudience.PROFILE, List.of(), List.of(), true, "id", "",
                false));

        assertThatThrownBy(() -> verifier.verify(tool("none", Map.of()))).hasMessageContaining("no access rule");
        assertThatThrownBy(() -> verifier.verify(tool("policy", Map.of()))).hasMessageContaining("unknown policy");
        assertThatThrownBy(() -> verifier.verify(tool("delete", Map.of("id", Map.of()))))
                .hasMessageContaining("needs the arguments");
        assertThatThrownBy(() -> verifier.verify(McpSchema.Tool.builder("delete", Map.of("type", "object")).build()))
                .hasMessageContaining("needs the arguments");
        assertThatThrownBy(() -> verifier.verify(tool("delete", Map.of("confirm", Map.of()))))
                .hasMessageContaining("needs the arguments");
        assertThatCode(() -> verifier.verify(tool("delete", Map.of("id", Map.of(), "confirm", Map.of()))))
                .doesNotThrowAnyException();
        assertThatCode(verifier::afterSingletonsInstantiated).doesNotThrowAnyException();
    }

    @Test
    void theExtractorHandsTheCallerToTheTools() {
        McpCallerContextExtractor extractor = new McpCallerContextExtractor(new McpCallers(List.of()));
        McpCaller caller = new McpCaller(McpCallerKind.OTHER, new TestingAuthenticationToken("x", null, "ROLE_X"),
                "principal:x");
        MockHttpServletRequest withCaller = new MockHttpServletRequest("POST", "/mcp");
        withCaller.setAttribute(McpCaller.CONTEXT_KEY, caller);
        MockHttpServletRequest without = new MockHttpServletRequest("POST", "/mcp");
        without.setRemoteAddr("192.0.2.9");

        assertThat(McpCaller.from(extractor.extract(ServerRequest.create(withCaller, List.of())))).contains(caller);
        SecurityContextHolder.clearContext();
        assertThat(McpCaller.from(extractor.extract(ServerRequest.create(without, List.of()))))
                .map(McpCaller::rateKey).isEqualTo(Optional.of("anonymous:192.0.2.9"));
    }
}
