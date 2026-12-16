/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.web.codex;

import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The registrar resolves its handler methods once when the class loads. A renamed handler fails that start-up with
 * a message naming the missing method; this guard is only reachable through reflection, because the two real
 * handlers exist.
 */
class CatalogRouteRegistrarHandlerTest {

    @Test
    void aMissingHandlerMethodFailsWithTheNameOfTheMethod() throws Exception {
        Method handler = CatalogRouteRegistrar.class.getDeclaredMethod("handler", Class.class, String.class,
                Class[].class);
        handler.setAccessible(true);

        assertThatThrownBy(() -> handler.invoke(null, CodexCategoryController.class, "renamedHandler",
                new Class<?>[]{String.class}))
                .isInstanceOf(InvocationTargetException.class)
                .cause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("reader handler CodexCategoryController#renamedHandler is missing")
                .hasCauseInstanceOf(NoSuchMethodException.class);
    }

    @Test
    void anExistingHandlerMethodIsResolved() throws Exception {
        Method handler = CatalogRouteRegistrar.class.getDeclaredMethod("handler", Class.class, String.class,
                Class[].class);
        handler.setAccessible(true);

        Object resolved = handler.invoke(null, Object.class, "toString", new Class<?>[0]);

        assertThat(resolved).isEqualTo(Object.class.getMethod("toString"));
    }
}
