/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.web.admin.AdminNotificationController;
import de.paladinsinn.torg.codex.web.codex.CodexNotificationController;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockAsyncContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Regression tests for the end of an SSE toast stream: when the emitter completes (logout, session
 * invalidation) or times out, Spring re-dispatches the request with an empty async result. That
 * re-dispatch must finish the response without falling back to a default view named after the
 * request path (which was included as {@code notifications/notifications/stream} and logged a
 * {@code NoResourceFoundException} warning for every closed stream).
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class NotificationStreamCompletionTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private WebNotificationSupport notificationSupport;

    @Autowired
    private SseNotificationBroadcaster broadcaster;

    @Test
    void closedReaderStreamFinishesWithoutDefaultViewRendering() throws Exception {
        MockMvc mockMvc = readerMockMvc();
        MockHttpSession session = new MockHttpSession();
        String channelId = channelFor(session);

        MvcResult opened = openStream(mockMvc, WebNotificationSupport.CODEX_STREAM_ENDPOINT, session);
        broadcaster.closeChannel(channelId);

        assertRedispatchFinishesCleanly(mockMvc, opened);
    }

    @Test
    void timedOutReaderStreamFinishesWithoutDefaultViewRendering() throws Exception {
        MockMvc mockMvc = readerMockMvc();
        MockHttpSession session = new MockHttpSession();
        String channelId = channelFor(session);

        MvcResult opened = openStream(mockMvc, WebNotificationSupport.CODEX_STREAM_ENDPOINT, session);
        fireContainerTimeout(opened);

        assertRedispatchFinishesCleanly(mockMvc, opened);
        assertThat(broadcaster.activeEmitterCount(channelId)).isZero();
    }

    @Test
    void closedAdminStreamFinishesWithoutDefaultViewRendering() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                        new AdminNotificationController(notificationSupport),
                        new CodexNotificationController(notificationSupport))
                .build();
        MockHttpSession session = new MockHttpSession();
        String channelId = channelFor(session);

        MvcResult opened = openStream(mockMvc, WebNotificationSupport.ADMIN_STREAM_ENDPOINT, session);
        broadcaster.closeChannel(channelId);

        assertRedispatchFinishesCleanly(mockMvc, opened);
    }

    private MockMvc readerMockMvc() {
        return MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    private String channelFor(final MockHttpSession session) {
        MockHttpServletRequest seed = new MockHttpServletRequest();
        seed.setSession(session);
        return notificationSupport.getOrCreateChannelId(seed, true);
    }

    private static MvcResult openStream(final MockMvc mockMvc, final String path, final MockHttpSession session)
            throws Exception {
        MvcResult opened = mockMvc.perform(get(path)
                        .session(session)
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andReturn();
        assertThat(opened.getRequest().isAsyncStarted()).isTrue();
        assertThat(opened.getResponse().getContentAsString()).contains(":connected");
        return opened;
    }

    private static void fireContainerTimeout(final MvcResult opened) throws IOException {
        MockAsyncContext asyncContext = (MockAsyncContext) opened.getRequest().getAsyncContext();
        assertThat(asyncContext).isNotNull();
        for (AsyncListener listener : asyncContext.getListeners()) {
            listener.onTimeout(new AsyncEvent(asyncContext));
        }
    }

    private static void assertRedispatchFinishesCleanly(final MockMvc mockMvc, final MvcResult opened)
            throws Exception {
        MvcResult redispatched = mockMvc.perform(asyncDispatch(opened)).andReturn();

        assertThat(redispatched.getResolvedException()).isNull();
        assertThat(redispatched.getModelAndView()).isNull();
        assertThat(redispatched.getResponse().getIncludedUrl()).isNull();
        assertThat(redispatched.getResponse().getForwardedUrl()).isNull();
        assertThat(redispatched.getResponse().getStatus()).isEqualTo(200);
    }
}
