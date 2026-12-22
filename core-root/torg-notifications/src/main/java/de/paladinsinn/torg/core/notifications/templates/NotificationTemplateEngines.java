/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.resolve.ResourceCodeResolver;

import java.nio.file.Path;

/** Creates the JTE engines of the notifications (T1, ADR-055). */
public final class NotificationTemplateEngines {
    /** The package of the precompiled HTML frame of this module. */
    public static final String FRAME_PACKAGE = "de.paladinsinn.torg.core.notifications.templates.jte";

    private NotificationTemplateEngines() {
    }

    /** @return the engine with the precompiled HTML frame of the emails */
    public static TemplateEngine frames() {
        return TemplateEngine.createPrecompiled(null, ContentType.Html,
                NotificationTemplateEngines.class.getClassLoader(), FRAME_PACKAGE);
    }

    /**
     * @param packageName the package of the message templates that the application precompiled with
     *                    {@code ContentType.Plain}
     * @return the engine of the precompiled message templates; the native build needs it (ADR-051)
     */
    public static TemplateEngine precompiled(String packageName, ClassLoader classLoader) {
        return TemplateEngine.createPrecompiled(null, ContentType.Plain, classLoader, packageName);
    }

    /**
     * @param sourceRoot     the class path root of the message templates
     * @param classDirectory the directory for the compiled templates
     * @return an engine that compiles the message templates at runtime, for development and tests on the JVM
     */
    public static TemplateEngine runtime(String sourceRoot, Path classDirectory, ClassLoader classLoader) {
        return TemplateEngine.create(new ResourceCodeResolver(sourceRoot, classLoader), classDirectory,
                ContentType.Plain, classLoader);
    }
}
