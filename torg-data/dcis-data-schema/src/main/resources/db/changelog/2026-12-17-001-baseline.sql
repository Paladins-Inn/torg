-- Copyright (c) 2026 Roland T. Lichti
-- SPDX-License-Identifier: AGPL-3.0-or-later
-- Schema baseline of DCIS (ADR-047, decision of 2026-12-17): the schema that the retired chain 2026-12-12-001-expand,
-- 2026-12-14-001-expand, 2026-12-14-002-migrate, and 2026-12-14-003-contract produced, generated with
-- pg_dump --schema-only and cleaned (no owner, grant, or SET statements; no schema names; no torg_image, which the
-- torg-images changelog creates; no databasechangelog tables).
-- Applied changesets are immutable: never edit this file, add a new changeset instead.

CREATE TABLE dcis_operative (
    id uuid NOT NULL,
    version integer DEFAULT 0 NOT NULL,
    created timestamp with time zone NOT NULL,
    modified timestamp with time zone,
    deleted timestamp with time zone,
    namespace character varying(100) NOT NULL,
    name character varying(100) NOT NULL,
    xp bigint DEFAULT 0 NOT NULL,
    money bigint DEFAULT 0 NOT NULL,
    description character varying(5000),
    notes character varying(5000),
    faction_slug character varying(128) DEFAULT 'delphi-council'::character varying NOT NULL,
    cosm_slug character varying(128) DEFAULT 'core-earth'::character varying NOT NULL,
    occupation character varying(100),
    portrait_url character varying(500)
);

COMMENT ON TABLE dcis_operative IS 'The operatives (Storm Knights) of the Torganized Play.';

COMMENT ON COLUMN dcis_operative.deleted IS 'Set when the operative has been retired.';

COMMENT ON COLUMN dcis_operative.namespace IS 'The namespace (owning player) of the operative.';

COMMENT ON COLUMN dcis_operative.notes IS 'Delphi Council internal notes.';

COMMENT ON COLUMN dcis_operative.faction_slug IS 'The faction (tenant) the operative belongs to.';

COMMENT ON COLUMN dcis_operative.cosm_slug IS 'The slug of the cosm of the operative.';

COMMENT ON COLUMN dcis_operative.occupation IS 'The occupation of the operative (free text).';

COMMENT ON COLUMN dcis_operative.portrait_url IS 'The portrait, either an uploaded image (/images/uuid) or an external https url.';

CREATE TABLE dcis_operative_history (
    operative_id uuid NOT NULL,
    created timestamp with time zone NOT NULL,
    modified timestamp with time zone,
    deleted timestamp with time zone,
    mission_uid uuid NOT NULL,
    mission_name character varying(100) NOT NULL,
    mission_date timestamp with time zone NOT NULL,
    xp bigint DEFAULT 5 NOT NULL,
    payment bigint DEFAULT 200 NOT NULL,
    success character varying(32) DEFAULT 'NONE'::character varying NOT NULL,
    report character varying(5000)
);

COMMENT ON TABLE dcis_operative_history IS 'The personnel file entries (missions) of the operatives.';

ALTER TABLE ONLY dcis_operative_history
    ADD CONSTRAINT dcis_operative_history_operative_mission_uk UNIQUE (operative_id, mission_uid);

ALTER TABLE ONLY dcis_operative
    ADD CONSTRAINT dcis_operative_namespace_name_uk UNIQUE (namespace, name);

ALTER TABLE ONLY dcis_operative
    ADD CONSTRAINT dcis_operative_pk PRIMARY KEY (id);

CREATE INDEX dcis_operative_faction_idx ON dcis_operative USING btree (faction_slug);

CREATE INDEX dcis_operative_namespace_idx ON dcis_operative USING btree (namespace);

ALTER TABLE ONLY dcis_operative_history
    ADD CONSTRAINT dcis_operative_history_operative_fk FOREIGN KEY (operative_id) REFERENCES dcis_operative(id) ON DELETE CASCADE;
