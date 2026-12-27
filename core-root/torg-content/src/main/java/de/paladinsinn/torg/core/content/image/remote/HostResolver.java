/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.remote;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * Resolves a host name to its addresses. The production resolver is the one of the JDK; tests map synthetic names.
 */
@FunctionalInterface
public interface HostResolver {
    /** The resolver of the JDK. */
    HostResolver SYSTEM = InetAddress::getAllByName;

    /**
     * @param host the host name or an IP literal.
     * @return all addresses of the host.
     * @throws UnknownHostException if the host has no address.
     */
    InetAddress[] resolve(String host) throws UnknownHostException;
}
