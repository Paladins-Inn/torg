/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * A client that closed its connection (for example a browser leaving a page with an open notification stream) is
 * no technical failure: the reader advice neither logs an {@code ERROR} nor renders an error page into the unusable
 * response (ADR-022, ADR-023), while other exceptions still get the error page.
 */
class CodexExceptionAdviceTest {

    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final Logger adviceLogger = (Logger) LoggerFactory.getLogger(CodexExceptionAdvice.class);
    private Level originalLevel;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        originalLevel = adviceLogger.getLevel();
        adviceLogger.setLevel(Level.DEBUG);
        appender.start();
        adviceLogger.addAppender(appender);
        mockMvc = MockMvcBuilders.standaloneSetup(new FailingController())
                .setControllerAdvice(new CodexExceptionAdvice(mock(CodexViewMapper.class)))
                .build();
    }

    @AfterEach
    void tearDown() {
        adviceLogger.detachAppender(appender);
        adviceLogger.setLevel(originalLevel);
    }

    @Test
    void aDisconnectedClientIsLoggedAtDebugWithoutAnErrorPage() throws Exception {
        MvcResult result = mockMvc.perform(get("/disconnected"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Cache-Control"))
                .andReturn();

        assertThat(result.getModelAndView()).as("nothing is rendered into the unusable response").isNull();

        assertThat(appender.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.DEBUG);
            assertThat(event.getFormattedMessage()).isEqualTo("Client disconnected before the response was complete");
            assertThat(event.getKeyValuePairs()).anySatisfy(pair -> {
                assertThat(pair.key).isEqualTo("requestPath");
                assertThat(pair.value).isEqualTo("/disconnected");
            });
        });
    }

    @Test
    void otherFailuresStillGetTheErrorPageAndAnErrorLog() throws Exception {
        mockMvc.perform(get("/broken"))
                .andExpect(status().isInternalServerError())
                .andExpect(header().string("Cache-Control", "private, no-store"))
                .andExpect(view().name("codex/pages/notFound"));

        assertThat(appender.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getFormattedMessage()).isEqualTo("Unhandled technical failure in reader UI controller");
        });
    }

    /** Controller in the advice's package, failing on purpose. */
    @RestController
    static class FailingController {

        @GetMapping("/disconnected")
        String disconnected() throws AsyncRequestNotUsableException {
            throw new AsyncRequestNotUsableException("Servlet container error notification for disconnected client");
        }

        @GetMapping("/broken")
        String broken() {
            throw new IllegalStateException("broken");
        }
    }
}
