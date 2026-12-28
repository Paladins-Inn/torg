#!/usr/bin/env python3
# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Moves the versions of the release components (ADR-048): snapshots only on change, consumers on releases.

release-please releases a component and keeps its release version afterwards (skip-snapshot). This tool does the rest:

* ``snapshot``: a component with a release-relevant change since its release tag moves to the next patch snapshot.
* ``follow``: every reference of a consumer moves to the latest release of its dependency, and the consumer moves to a
  snapshot. A reference to the current snapshot of an unreleased dependency (set by ``use-snapshot``) stays. A schema
  consumer moves only when the new schema release lies outside the compatibility range of its schema release.
* ``use-snapshot CONSUMER DEPENDENCY``: the consumer references the snapshot of the dependency on purpose.
* ``reconcile``: unchanged components get their release versions back, every reference points to a release.
* ``guard COMPONENT``: fails if the component references a snapshot of another component.
* ``labels COMPONENT``: prints the labels that release-please needs on an open release pull request of the component.
* ``untagged``: prints the release tags that do not exist yet, although the manifest names their versions.

The components and their references are listed in ``components.json`` next to this file. Every system has a
configuration and a manifest of release-please of its own in ``.github/release-please``; this tool reads all of them.
Every command prints its plan; ``--dry-run`` changes no file. Only the Python standard library is used.
"""
from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field
from pathlib import Path

RELEASE_PLEASE = Path(".github/release-please")
# The label of release-please for a configuration that sets none.
DEFAULT_LABEL = "autorelease: pending"
NS = {"m": "http://maven.apache.org/POM/4.0.0"}
RELEVANT_TYPES = {"feat", "fix", "perf", "deps", "revert"}
HEADER = re.compile(r"^(?P<type>\w+)(?:\([^)]*\))?(?P<bang>!)?: ")
VERSION = re.compile(r"^(\d+)\.(\d+)\.(\d+)(-SNAPSHOT)?$")
# The first element of a POM that may hold <version> elements of its own; the project version stands before it.
AFTER_COORDINATES = re.compile(
    r"<(properties|dependencyManagement|dependencies|build|modules|profiles|repositories|pluginRepositories|"
    r"distributionManagement|reporting)\b")


class VersionError(Exception):
    """A file does not hold the expected version element."""


# ---- versions ----------------------------------------------------------------------------------------------------

def is_snapshot(version: str) -> bool:
    return version.endswith("-SNAPSHOT")


def parse(version: str) -> tuple[int, int, int]:
    match = VERSION.match(version)
    if not match:
        raise VersionError(f"not a version: {version}")
    return int(match.group(1)), int(match.group(2)), int(match.group(3))


def next_snapshot(release: str) -> str:
    major, minor, patch = parse(release)
    return f"{major}.{minor}.{patch + 1}-SNAPSHOT"


def compatible(referenced: str, release: str) -> bool:
    """True if a schema release lies in the range of the current and the next minor version of the referenced one."""
    ref_major, ref_minor, _ = parse(referenced)
    major, minor, _ = parse(release)
    return major == ref_major and ref_minor <= minor < ref_minor + 2


def schema_range(referenced: str) -> str:
    major, minor, _ = parse(referenced)
    return f"[{major}.{minor}.0,{major}.{minor + 2}.0)"


# ---- POM and version files ---------------------------------------------------------------------------------------

def _parent_span(text: str) -> tuple[int, int] | None:
    start = text.find("<parent>")
    if start < 0:
        return None
    end = text.find("</parent>", start)
    return start, end + len("</parent>")


def _root(text: str) -> ET.Element:
    return ET.fromstring(text.encode("utf-8"))


def project_version(text: str) -> str | None:
    return _root(text).findtext("m:version", namespaces=NS)


def parent_coordinates(text: str) -> tuple[str, str, str] | None:
    parent = _root(text).find("m:parent", NS)
    if parent is None:
        return None
    return (parent.findtext("m:groupId", namespaces=NS), parent.findtext("m:artifactId", namespaces=NS),
            parent.findtext("m:version", namespaces=NS))


def property_value(text: str, name: str) -> str | None:
    properties = _root(text).find("m:properties", NS)
    if properties is None:
        return None
    return properties.findtext(f"m:{name}", namespaces=NS)


def set_project_version(text: str, version: str) -> str:
    old = project_version(text)
    if old is None:
        raise VersionError("the POM has no project version")
    span = _parent_span(text)
    begin = span[1] if span else text.find("<project")
    limit = AFTER_COORDINATES.search(text, begin)
    region_end = limit.start() if limit else len(text)
    region = text[begin:region_end]
    new_region, count = re.subn(r"<version>\s*" + re.escape(old) + r"\s*</version>", f"<version>{version}</version>",
                                region, count=1)
    if count != 1:
        raise VersionError("the project version was not found")
    return text[:begin] + new_region + text[region_end:]


def set_parent_version(text: str, version: str) -> str:
    span = _parent_span(text)
    if span is None:
        raise VersionError("the POM has no parent")
    block = text[span[0]:span[1]]
    new_block, count = re.subn(r"<version>[^<]*</version>", f"<version>{version}</version>", block, count=1)
    if count != 1:
        raise VersionError("the parent has no version")
    return text[:span[0]] + new_block + text[span[1]:]


def set_property(text: str, name: str, value: str) -> str:
    start = text.find("<properties>")
    end = text.find("</properties>", start)
    if start < 0 or end < 0:
        raise VersionError("the POM has no properties")
    block = text[start:end]
    new_block, count = re.subn(r"<" + re.escape(name) + r">[^<]*</" + re.escape(name) + ">",
                               f"<{name}>{value}</{name}>", block, count=1)
    if count != 1:
        raise VersionError(f"the property {name} was not found")
    return text[:start] + new_block + text[end:]


def set_version_file(text: str, version: str) -> str:
    """Replaces the value of every line key=<version> of a version properties file."""
    new_text, count = re.subn(r"(?m)^([\w.-]+\s*=\s*)\d+\.\d+\.\d+(?:-SNAPSHOT)?(\s*)$",
                              lambda m: m.group(1) + version + m.group(2), text)
    if count == 0:
        raise VersionError("the version file holds no version")
    return new_text


# ---- repository ---------------------------------------------------------------------------------------------------

@dataclass
class Reference:
    dependency: str
    file: str
    kind: str
    name: str | None = None
    range: str | None = None


@dataclass
class Component:
    key: str
    tag: str
    paths: list[str]
    artifacts: list[str]
    version_files: list[str]
    own_properties: list[dict]
    references: list[Reference]
    schema: bool = False
    change_exclude: list[str] = field(default_factory=list)
    publish: list[str] = field(default_factory=list)


class Repository:
    """The working tree of the repository: files, tags, and commits."""

    def __init__(self, root: Path, config: Path | None = None):
        self.root = root
        data = json.loads((config or Path(__file__).with_name("components.json")).read_text(encoding="utf-8"))
        self.components: dict[str, Component] = {}
        for key, entry in data["components"].items():
            self.components[key] = Component(
                key=key, tag=entry["tag"], paths=entry["paths"], artifacts=entry["artifacts"],
                version_files=entry.get("versionFiles", []), own_properties=entry.get("ownProperties", []),
                references=[Reference(dependency=key, file=r["file"], kind=r["kind"], name=r.get("name"),
                                      range=r.get("range")) for r in entry.get("references", [])],
                schema=entry.get("schema", False), change_exclude=entry.get("changeExclude", []),
                publish=entry.get("publish", []))
        self.manifest = self.read_manifests()
        self.changed_files: dict[str, str] = {}

    # release-please
    def read_manifests(self) -> dict[str, str]:
        """The release versions of all systems: every system has a manifest of its own."""
        manifest: dict[str, str] = {}
        for path in sorted((self.root / RELEASE_PLEASE).glob("*-manifest.json")):
            entries = json.loads(path.read_text(encoding="utf-8"))
            if twice := manifest.keys() & entries.keys():
                raise VersionError(f"{path.name}: {', '.join(sorted(twice))} is in another manifest too")
            manifest.update(entries)
        if not manifest:
            raise VersionError(f"no manifest of release-please in {RELEASE_PLEASE}")
        return manifest

    def labels(self, name: str) -> list[str]:
        """The labels of an open release pull request of the component with this package path or component name."""
        for path in sorted((self.root / RELEASE_PLEASE).glob("*-config.json")):
            config = json.loads(path.read_text(encoding="utf-8"))
            for key, package in config["packages"].items():
                if name in (key, package.get("component")):
                    return config.get("label", DEFAULT_LABEL).split(",")
        raise VersionError(f"no configuration of release-please names the component {name}")

    # files
    def read(self, path: str) -> str:
        if path in self.changed_files:
            return self.changed_files[path]
        return (self.root / path).read_text(encoding="utf-8")

    def write(self, path: str, text: str) -> None:
        if text != self.read(path):
            self.changed_files[path] = text

    def flush(self) -> None:
        for path, text in self.changed_files.items():
            (self.root / path).write_text(text, encoding="utf-8")

    def git(self, *args: str) -> str:
        return subprocess.run(["git", *args], cwd=self.root, check=True, capture_output=True, text=True).stdout

    def show(self, revision: str, path: str) -> str | None:
        result = subprocess.run(["git", "show", f"{revision}:{path}"], cwd=self.root, capture_output=True, text=True)
        return result.stdout if result.returncode == 0 else None

    def poms(self, component: Component) -> list[str]:
        files = self.git("ls-files", "--", *[f"{p}/pom.xml" for p in component.paths],
                         *[f"{p}/**/pom.xml" for p in component.paths]).split()
        return sorted(set(files))

    def owner(self, path: str) -> Component | None:
        best = None
        for component in self.components.values():
            for prefix in component.paths:
                if path == prefix or path.startswith(prefix + "/"):
                    if best is None or len(prefix) > len(best[1]):
                        best = (component, prefix)
        return best[0] if best else None

    def component(self, name: str) -> Component:
        """The component of a package path or of a tag name, for example dcis-root or dcis."""
        if name in self.components:
            return self.components[name]
        for component in self.components.values():
            if component.tag == name:
                return component
        raise VersionError(f"unknown component: {name}")

    # versions
    def release(self, component: Component) -> str:
        return self.manifest[component.key]

    def version(self, component: Component) -> str:
        return project_version(self.read(f"{component.paths[0]}/pom.xml"))

    def tag(self, component: Component) -> str:
        return f"{component.tag}/v{self.release(component)}"

    def has_tag(self, component: Component) -> bool:
        return bool(self.git("tag", "-l", self.tag(component)).strip())

    def untagged(self) -> list[str]:
        """The tags of the releases in the manifests that do not exist yet; a new component has no release."""
        return [self.tag(c) for c in self.components.values()
                if not is_snapshot(self.release(c)) and not self.has_tag(c)]

    def reference_value(self, reference: Reference, text: str | None = None) -> str | None:
        text = self.read(reference.file) if text is None else text
        if reference.kind == "parent":
            coordinates = parent_coordinates(text)
            return coordinates[2] if coordinates else None
        return property_value(text, reference.name)

    def set_reference(self, reference: Reference, value: str) -> None:
        text = self.read(reference.file)
        text = set_parent_version(text, value) if reference.kind == "parent" else \
            set_property(text, reference.name, value)
        if reference.range and not is_snapshot(value):
            text = set_property(text, reference.range, schema_range(value))
        self.write(reference.file, text)

    def set_version(self, component: Component, version: str) -> None:
        old = self.version(component)
        own = set(component.artifacts)
        for pom in self.poms(component):
            text = self.read(pom)
            if project_version(text) == old:
                text = set_project_version(text, version)
            coordinates = parent_coordinates(text)
            if coordinates and f"{coordinates[0]}:{coordinates[1]}" in own and coordinates[2] == old:
                text = set_parent_version(text, version)
            self.write(pom, text)
        for path in component.version_files:
            self.write(path, set_version_file(self.read(path), version))
        for entry in component.own_properties:
            self.write(entry["file"], set_property(self.read(entry["file"]), entry["name"], version))

    # changes
    def relevant_commits(self, component: Component) -> list[str]:
        """The release-relevant commits on the paths of the component since its release tag."""
        if not self.has_tag(component):
            return ["(no release tag)"]
        excludes = [f":(exclude){p}" for p in component.change_exclude]
        log = self.git("log", "--no-merges", "--format=%H%x1f%B%x1e", f"{self.tag(component)}..HEAD", "--",
                       *component.paths, *excludes)
        found = []
        for record in filter(None, (r.strip() for r in log.split("\x1e"))):
            sha, _, message = record.partition("\x1f")
            header = HEADER.match(message)
            if header and (header.group("type") in RELEVANT_TYPES or header.group("bang")
                           or "BREAKING CHANGE:" in message or "BREAKING-CHANGE:" in message):
                found.append(f"{sha[:8]} {message.splitlines()[0]}")
        return found

    def references_of(self, component: Component) -> list[Reference]:
        """The references in the files of the component to other components."""
        return [r for c in self.components.values() for r in c.references
                if (owner := self.owner(r.file)) is not None and owner.key == component.key]

    def changed_references(self, component: Component) -> list[str]:
        """References of the component whose values differ from those at its release tag.

        A snapshot at the release tag pinned nothing (releases before ADR-048 changed in 2026-12): moving it to a
        release is no change.
        """
        if not self.has_tag(component):
            return []
        changed = []
        for reference in self.references_of(component):
            old_text = self.show(self.tag(component), reference.file)
            old = self.reference_value(reference, old_text) if old_text else None
            if old is not None and is_snapshot(old) and not is_snapshot(self.reference_value(reference)):
                continue
            if old != self.reference_value(reference):
                changed.append(f"{reference.file} {reference.name or 'parent'} {old} -> "
                               f"{self.reference_value(reference)}")
        return changed


# ---- commands -----------------------------------------------------------------------------------------------------

class Planner:
    def __init__(self, repository: Repository):
        self.repo = repository
        self.messages: list[str] = []

    def note(self, message: str) -> None:
        self.messages.append(message)

    def bump(self, component: Component, reason: str) -> None:
        version = self.repo.version(component)
        # A new component enters the manifest with its snapshot (ADR-048) and keeps it until its first release.
        if version == self.repo.release(component) and not is_snapshot(version):
            target = next_snapshot(version)
            self.repo.set_version(component, target)
            self.note(f"{component.tag}: {version} -> {target} ({reason})")

    def snapshot(self) -> None:
        for component in self.repo.components.values():
            if self.repo.version(component) != self.repo.release(component):
                continue
            commits = self.repo.relevant_commits(component)
            references = self.repo.changed_references(component)
            if commits or references:
                self.bump(component, "changed: " + ", ".join((commits + references)[:3]))

    def follow(self, keep_snapshots: bool = True) -> None:
        consumers: list[str] = []
        for dependency in self.repo.components.values():
            release = self.repo.release(dependency)
            current = self.repo.version(dependency)
            for reference in dependency.references:
                value = self.repo.reference_value(reference)
                if value == release:
                    continue
                if keep_snapshots and is_snapshot(value) and value == current and current != release:
                    continue  # use-snapshot: the dependency is not released yet
                if dependency.schema and not is_snapshot(value) and compatible(value, release):
                    continue  # the schema release lies in the compatibility range
                self.repo.set_reference(reference, release)
                self.note(f"{reference.file}: {dependency.tag} {value} -> {release}")
                owner = self.repo.owner(reference.file)
                if owner is not None and owner.key not in consumers:
                    consumers.append(owner.key)
        for key in consumers:
            # Only a reference that differs from the one at the release tag of the consumer changes the consumer.
            changed = self.repo.changed_references(self.repo.components[key])
            if changed:
                self.bump(self.repo.components[key], "references changed since the release: " + ", ".join(changed))

    def use_snapshot(self, consumer_key: str, dependency_key: str) -> None:
        consumer = self.repo.component(consumer_key)
        dependency = self.repo.component(dependency_key)
        self.bump(dependency, f"snapshot used by {consumer.tag}")
        target = self.repo.version(dependency)
        references = [r for r in dependency.references
                      if (owner := self.repo.owner(r.file)) is not None and owner.key == consumer.key]
        if not references:
            raise VersionError(f"{consumer.tag} does not reference {dependency.tag}")
        for reference in references:
            self.repo.set_reference(reference, target)
            self.note(f"{reference.file}: {dependency.tag} -> {target}")
        self.bump(consumer, f"uses the snapshot of {dependency.tag}")

    def reconcile(self) -> None:
        reset = []
        for component in self.repo.components.values():
            release = self.repo.release(component)
            version = self.repo.version(component)
            if version != release and not self.repo.relevant_commits(component):
                self.repo.set_version(component, release)
                reset.append(component)
                self.note(f"{component.tag}: {version} -> {release} (no change since {self.repo.tag(component)})")
        self.follow(keep_snapshots=False)

    def guard(self, component_key: str) -> list[str]:
        component = self.repo.component(component_key)
        found = []
        for reference in self.repo.references_of(component):
            value = self.repo.reference_value(reference)
            if value and is_snapshot(value):
                found.append(f"{reference.file}: {reference.dependency} {value}")
        return found


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--root", type=Path, default=Path("."), help="root of the repository")
    parser.add_argument("--config", type=Path, help="components.json (default: next to this script)")
    parser.add_argument("--dry-run", action="store_true", help="print the plan, change no file")
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("snapshot")
    commands.add_parser("follow")
    commands.add_parser("reconcile")
    use = commands.add_parser("use-snapshot")
    use.add_argument("consumer")
    use.add_argument("dependency")
    guard = commands.add_parser("guard")
    guard.add_argument("component")
    labels = commands.add_parser("labels")
    labels.add_argument("component")
    commands.add_parser("untagged")
    arguments = parser.parse_args(argv)

    repository = Repository(arguments.root.resolve(), arguments.config)
    if arguments.command in ("labels", "untagged"):
        for line in repository.labels(arguments.component) if arguments.command == "labels" else repository.untagged():
            print(line)
        return 0
    planner = Planner(repository)
    if arguments.command == "guard":
        found = planner.guard(arguments.component)
        for line in found:
            print(f"::error::snapshot reference: {line}")
        if found:
            print("Release the dependencies first; versions.yml (follow) then moves the references to the releases.")
        return 1 if found else 0
    if arguments.command == "snapshot":
        planner.snapshot()
    elif arguments.command == "follow":
        planner.follow()
    elif arguments.command == "reconcile":
        planner.reconcile()
    else:
        planner.use_snapshot(arguments.consumer, arguments.dependency)
    for message in planner.messages:
        print(message)
    if not planner.messages:
        print("nothing to change")
    if not arguments.dry_run:
        repository.flush()
    return 0


if __name__ == "__main__":
    sys.exit(main())
