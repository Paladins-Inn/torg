/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;

/**
 * Minimal Spring Boot application for the persistence integration tests.
 */
@SpringBootConfiguration
@EnableAutoConfiguration
@EnableCenData
public class CenDataTestApplication {
}
