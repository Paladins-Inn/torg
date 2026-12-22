/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.service;

import io.micrometer.context.ContextRegistry;
import io.micrometer.context.ThreadLocalAccessor;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/** The delivery threads get the observability context, never a security context (constitution II). */
class NotificationTaskDecoratorTest {
    private static final ThreadLocal<String> SESSION = new ThreadLocal<>();
    private static final ThreadLocal<String> SECURITY = new ThreadLocal<>();

    private final ContextRegistry registry = new ContextRegistry()
            .registerThreadLocalAccessor(new Accessor("torg.test.session-id", SESSION))
            .registerThreadLocalAccessor(new Accessor("org.springframework.security.test.SecurityContext", SECURITY));

    @Test
    void handsOverTheObservabilityContextAndClearsTheSecurityContext() throws Exception {
        var decorator = new NotificationTaskDecorator(registry);
        var seen = new ArrayList<String>();
        var after = new ArrayList<String>();
        SESSION.set("session-1");
        SECURITY.set("caller");
        Runnable task;
        try {
            task = decorator.decorate(() -> {
                seen.add(SESSION.get());
                seen.add(SECURITY.get());
                LocaleContextHolder.setLocale(Locale.GERMAN);
            });
        } finally {
            SESSION.remove();
            SECURITY.remove();
        }
        try (var executor = Executors.newSingleThreadExecutor()) {
            executor.submit(() -> {
                SECURITY.set("leaked");
                task.run();
                after.add(SESSION.get());
                after.add(SECURITY.get());
                after.add(LocaleContextHolder.getLocaleContext() == null ? "no-locale" : "locale");
            }).get();
        }

        assertThat(seen).containsExactly("session-1", null);
        assertThat(after).containsExactly(null, null, "no-locale");
    }

    @Test
    void theDefaultRegistryIsTheGlobalOne() {
        var ran = new ArrayList<Boolean>();
        new NotificationTaskDecorator().decorate(() -> ran.add(true)).run();
        assertThat(ran).containsExactly(true);
    }

    @Test
    void securityContextsAreRecognisedByTheirKey() {
        assertThat(List.of("org.springframework.security.core.context.SecurityContext", "Security", "session"))
                .extracting(NotificationTaskDecorator::isSecurityContext).containsExactly(true, true, false);
    }

    private record Accessor(String key, ThreadLocal<String> local) implements ThreadLocalAccessor<String> {
        @Override
        public String getValue() {
            return local.get();
        }

        @Override
        public void setValue(String value) {
            local.set(value);
        }

        @Override
        public void setValue() {
            local.remove();
        }
    }
}
