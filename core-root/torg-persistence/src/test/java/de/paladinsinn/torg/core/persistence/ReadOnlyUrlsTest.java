/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The derivation follows the service names of CloudNativePG (ADR-049).
 */
class ReadOnlyUrlsTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            jdbc:postgresql://dcis-rw:5432/app|jdbc:postgresql://dcis-r:5432/app
            jdbc:postgresql://dcis-rw.torganized-play:5432/app|jdbc:postgresql://dcis-r.torganized-play:5432/app
            jdbc:postgresql://dcis-rw.torganized-play.svc.cluster.local/app|jdbc:postgresql://dcis-r.torganized-play.svc.cluster.local/app
            jdbc:postgresql://dcis-rw:5432/app?sslmode=require&ApplicationName=dcis|jdbc:postgresql://dcis-r:5432/app?sslmode=require&ApplicationName=dcis
            jdbc:postgresql://dcis-rw|jdbc:postgresql://dcis-r
            jdbc:postgresql://dcis-rw?sslmode=require|jdbc:postgresql://dcis-r?sslmode=require
            jdbc:postgresql://dcis-rw:5432,other-rw:5432/app|jdbc:postgresql://dcis-r:5432,other-r:5432/app
            """)
    void replacesTheServiceSuffixOfTheHost(final String primary, final String expected) {
        assertThat(ReadOnlyUrls.derive(primary, ReadOnlyTarget.ANY)).isEqualTo(expected);
    }

    @Test
    void usesTheSuffixOfTheTarget() {
        assertThat(ReadOnlyUrls.derive("jdbc:postgresql://dcis-rw.ns:5432/app?x=y", ReadOnlyTarget.REPLICA))
                .isEqualTo("jdbc:postgresql://dcis-ro.ns:5432/app?x=y");
        assertThat(ReadOnlyTarget.ANY.suffix()).isEqualTo("-r");
        assertThat(ReadOnlyTarget.REPLICA.suffix()).isEqualTo("-ro");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            jdbc:postgresql://localhost:5432/test
            jdbc:postgresql://127.0.0.1:55432/test?loggerLevel=OFF
            jdbc:postgresql://[::1]:5432/test
            jdbc:postgresql://my-rw-db:5432/test
            jdbc:postgresql://dcis-rwx:5432/test
            jdbc:postgresql://dcis-r:5432/test
            jdbc:postgresql:///test
            not a url
            """)
    void keepsAUrlWithoutAnRwHost(final String url) {
        assertThat(ReadOnlyUrls.derive(url, ReadOnlyTarget.ANY)).isEqualTo(url);
    }

    @Test
    void doesNotChangeTheDatabaseNameOrTheParameters() {
        String url = "jdbc:postgresql://dcis-rw:5432/dcis-rw?options=-c%20search_path%3Ddcis-rw";
        assertThat(ReadOnlyUrls.derive(url, ReadOnlyTarget.ANY))
                .isEqualTo("jdbc:postgresql://dcis-r:5432/dcis-rw?options=-c%20search_path%3Ddcis-rw");
    }
}
