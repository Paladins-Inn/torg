/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import org.hibernate.annotations.IdGeneratorType;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.generator.EventType;
import org.hibernate.generator.GeneratorCreationContext;
import org.hibernate.id.enhanced.SequenceStyleGenerator;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Properties;

/**
 * Gives a new revision its number from the sequence {@value #SEQUENCE} (ADR-066), unless {@link Revisions#reserved()} reserved
 * a number for it. The sequence hands out single numbers and no blocks: the revisions of an object must follow each other in
 * the order of its changes, whichever application instance made them.
 */
public class RevisionNumberGenerator extends SequenceStyleGenerator {
    static final String SEQUENCE = "torg_revision_seq";

    @Override
    public void configure(final GeneratorCreationContext context, final Properties parameters) {
        parameters.setProperty(SEQUENCE_PARAM, SEQUENCE);
        parameters.setProperty(INCREMENT_PARAM, "1");
        super.configure(context, parameters);
    }

    @Override
    public boolean allowAssignedIdentifiers() {
        return true;
    }

    @Override
    public Object generate(final SharedSessionContractImplementor session, final Object owner, final Object currentValue,
                           final EventType eventType) {
        return currentValue != null ? currentValue : super.generate(session, owner, null, eventType);
    }

    /** Marks the number of a revision. */
    @IdGeneratorType(RevisionNumberGenerator.class)
    @Target(ElementType.FIELD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface Numbered {
    }
}
