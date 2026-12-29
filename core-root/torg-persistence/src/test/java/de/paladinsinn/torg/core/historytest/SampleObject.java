/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.historytest;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** An audited object with every kind of field that the entities of the applications use. */
@Entity
@Table(name = "sample_object")
@Audited(withModifiedFlag = true)
public class SampleObject extends SampleBase {
    static final int CONSTANT = 1;

    @Column(name = "name")
    String name;
    @Enumerated(EnumType.STRING)
    @Column(name = "state")
    State state;
    @jakarta.persistence.Transient
    String helper;
    @NotAudited
    @Column(name = "secret")
    String secret;
    @Embedded
    Picture picture;
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sample_object_tag", joinColumns = @JoinColumn(name = "object_id"))
    @Column(name = "tag", nullable = false)
    Set<String> tags = new HashSet<>();
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sample_object_member", joinColumns = @JoinColumn(name = "object_id"))
    Set<Member> members = new HashSet<>();
    @ElementCollection
    @CollectionTable(name = "sample_object_line", joinColumns = @JoinColumn(name = "object_id"))
    @OrderColumn(name = "position")
    @Column(name = "line", nullable = false)
    List<String> lines = new ArrayList<>();
    @ElementCollection
    @CollectionTable(name = "sample_object_text", joinColumns = @JoinColumn(name = "object_id"))
    @MapKeyColumn(name = "language")
    @Column(name = "text")
    Map<String, String> texts = new HashMap<>();

    protected SampleObject() {
    }

    SampleObject(final UUID id, final String name) {
        this.id = id;
        this.name = name;
    }

    enum State {
        OPEN, DONE
    }

    /** An embedded value whose fields may all be empty. */
    @Embeddable
    static class Picture {
        @Column(name = "picture_id")
        UUID image;
        @Column(name = "picture_alt")
        String alt;

        protected Picture() {
        }

        Picture(final UUID image, final String alt) {
            this.image = image;
            this.alt = alt;
        }
    }

    /** A member whose equality ignores its state, like the participants of a briefing of the DCIS. */
    @Embeddable
    static class Member {
        static final String CONSTANT = "x";

        @Column(name = "person", nullable = false)
        String person;
        @Enumerated(EnumType.STRING)
        @Column(name = "state")
        State state;

        protected Member() {
        }

        Member(final String person, final State state) {
            this.person = person;
            this.state = state;
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof Member member && Objects.equals(person, member.person);
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(person);
        }
    }
}
