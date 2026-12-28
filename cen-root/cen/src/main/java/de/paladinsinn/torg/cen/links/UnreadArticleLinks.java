/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.links;

import de.paladinsinn.torg.cen.application.port.in.ArticleLinkCommand;
import org.springframework.beans.factory.SmartInitializingSingleton;

import java.util.Objects;

/**
 * Reads the links of the articles that were stored before their links were (ADR-065). It runs while the application
 * starts, before the consumer of the events and the web server do, so nothing decides without the links. If it fails, the
 * application does not start. Each article has a transaction of its own, so a restart goes on where it stopped.
 */
public class UnreadArticleLinks implements SmartInitializingSingleton {
    private final ArticleLinkCommand links;

    /**
     * @param links the use case.
     */
    public UnreadArticleLinks(final ArticleLinkCommand links) {
        this.links = Objects.requireNonNull(links, "links");
    }

    @Override
    public void afterSingletonsInstantiated() {
        links.findUnread().forEach(links::readLinks);
    }
}
