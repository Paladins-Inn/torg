#!/usr/bin/env python3
# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Publishes the Maven artefacts of the release components to GitHub Packages (ADR-048): only what is missing.

``maven-packages.yml`` runs this tool after a push to main. Every published module of a component is checked on its own
(``publish`` in ``components.json``), so a run that was cut off leaves a gap that the next run closes:

* a release: the modules of the release in the manifest that GitHub Packages lacks. They are built from the release
  tag, or from the current commit while release-please has not created the tag yet.
* a snapshot: all modules of the component, if a file of them changed since the commit ``--since`` or if a module has no
  snapshot yet. A snapshot that references the replaced snapshot of a dependency waits: this is the state between the
  release of the dependency and ``versions.py follow``, whose push publishes it.

Each component is built from its own aggregator, never from the root of the reactor, with all tests; only a green build
is published. A dependency of this repository comes from the local repository if this run built it, otherwise from
GitHub Packages. ``--dry-run`` prints the plan and builds nothing. Only the Python standard library is used.
"""
from __future__ import annotations

import argparse
import base64
import http.client
import os
import subprocess
import sys
import tempfile
import time
import urllib.parse
from dataclasses import dataclass, field
from pathlib import Path

import versions
from versions import Component, Repository

PACKAGES_ID = "github-torg"
PACKAGES_URL = "https://maven.pkg.github.com/Paladins-Inn/torg"


class RegistryError(Exception):
    """GitHub Packages gives no clear answer, or it holds a part of a module."""


@dataclass(frozen=True)
class Module:
    path: str
    group: str
    artifact: str
    packaging: str


class Registry:
    """Asks GitHub Packages which files it holds. Only 404 means "missing"; any other error stops the run."""

    def __init__(self, url: str, user: str, token: str, attempts: int = 5, pause: float = 5.0):
        self.url = urllib.parse.urlsplit(url)
        self.authorization = "Basic " + base64.b64encode(f"{user}:{token}".encode()).decode()
        self.attempts = attempts
        self.pause = pause

    def status(self, path: str) -> int:
        connect = http.client.HTTPSConnection if self.url.scheme == "https" else http.client.HTTPConnection
        connection = connect(self.url.netloc, timeout=30)
        try:
            # GitHub Packages answers an existing file with a redirect to its storage, which is not followed.
            connection.request("GET", f"{self.url.path}/{path}", headers={"Authorization": self.authorization})
            return connection.getresponse().status
        finally:
            connection.close()

    def exists(self, path: str) -> bool:
        answer: object = None
        for attempt in range(self.attempts):
            if attempt:
                time.sleep(self.pause)
            try:
                answer = self.status(path)
            except (OSError, http.client.HTTPException) as error:
                answer = error
                continue
            if 200 <= answer < 400:
                return True
            if answer == 404:
                return False
        raise RegistryError(f"no answer about {path}: {answer}")

    def has_release(self, module: Module, version: str) -> bool:
        directory = f"{module.group.replace('.', '/')}/{module.artifact}/{version}"
        extensions = ["pom"] if module.packaging == "pom" else ["pom", module.packaging]
        found = [e for e in extensions if self.exists(f"{directory}/{module.artifact}-{version}.{e}")]
        if found and found != extensions:
            raise RegistryError(f"GitHub Packages holds only {', '.join(found)} of {module.artifact} {version}; delete "
                                "this version of the package and start the workflow again")
        return bool(found)

    def has_snapshot(self, module: Module, version: str) -> bool:
        return self.exists(f"{module.group.replace('.', '/')}/{module.artifact}/{version}/maven-metadata.xml")


@dataclass
class Step:
    """One component of the plan: build ``modules`` from ``tag`` (or the current commit) and deploy ``deploy``."""
    component: Component
    version: str
    modules: list[Module]
    deploy: list[Module]
    reason: str
    tag: str | None = None
    needs: list["Step"] = field(default_factory=list)

    def __str__(self) -> str:
        names = ", ".join(m.artifact for m in self.deploy)
        source = f"from {self.tag}" if self.tag else "from the current commit"
        action = f"publish {names}" if self.deploy else "build only"
        return f"{self.component.tag} {self.version} {source}: {action} ({self.reason})"


def read_module(path: str, text: str) -> Module:
    root = versions._root(text)
    parent = versions.parent_coordinates(text)
    return Module(path=path, group=root.findtext("m:groupId", namespaces=versions.NS) or parent[0],
                  artifact=root.findtext("m:artifactId", namespaces=versions.NS),
                  packaging=root.findtext("m:packaging", namespaces=versions.NS) or "jar")


class Planner:
    def __init__(self, repository: Repository, registry: Registry, since: str | None):
        self.repo = repository
        self.registry = registry
        self.since = since if since and self.is_ancestor(since) else None
        self.notes: list[str] = []
        self.errors: list[str] = []
        self.steps: list[Step] = []

    def is_ancestor(self, commit: str) -> bool:
        return subprocess.run(["git", "merge-base", "--is-ancestor", commit, "HEAD"], cwd=self.repo.root,
                              capture_output=True).returncode == 0

    def dependencies(self, component: Component) -> list[Component]:
        keys = {r.dependency for r in self.repo.references_of(component)} - {component.key}
        return [c for c in self.repo.components.values() if c.key in keys]

    def ordered(self) -> list[Component]:
        """The components in the order of their dependencies."""
        result: list[Component] = []

        def visit(component: Component) -> None:
            if component not in result:
                for dependency in self.dependencies(component):
                    visit(dependency)
                result.append(component)

        for component in self.repo.components.values():
            visit(component)
        return result

    def modules(self, component: Component, tag: str | None = None) -> list[Module]:
        """The published modules; a release may be older than a module of the list."""
        found = []
        for path in component.publish:
            text = self.repo.show(tag, f"{path}/pom.xml") if tag else self.repo.read(f"{path}/pom.xml")
            if text is not None:
                found.append(read_module(path, text))
        return found

    def snapshot_references(self, component: Component, tag: str | None = None) -> dict[str, str]:
        """The snapshots of other components that the POMs of the component reference."""
        found = {}
        for reference in self.repo.references_of(component):
            text = self.repo.show(tag, reference.file) if tag else None
            if tag and text is None:
                continue
            value = self.repo.reference_value(reference, text)
            if value and versions.is_snapshot(value):
                found[reference.dependency] = value
        return found

    def step_of(self, key: str) -> Step | None:
        return next((s for s in reversed(self.steps) if s.component.key == key), None)

    def add(self, step: Step) -> Step:
        step.needs = [s for d in self.dependencies(step.component) if (s := self.step_of(d.key)) is not None]
        self.steps.append(step)
        return step

    def plan_release(self, component: Component) -> None:
        release = self.repo.release(component)
        if versions.is_snapshot(release):
            return  # a new component without a release
        tag = self.repo.tag(component) if self.repo.has_tag(component) else None
        if tag is None and self.repo.version(component) != release:
            self.errors.append(f"{component.tag} {release} has no tag, and main has left this version; "
                               "GitHub Packages may lack this release")
            return
        modules = self.modules(component, tag)
        missing = [m for m in modules if not self.registry.has_release(m, release)]
        if not missing:
            return
        if snapshots := self.snapshot_references(component, tag):
            self.errors.append(f"the release {component.tag} {release} references snapshots: "
                               + ", ".join(f"{k} {v}" for k, v in snapshots.items()))
            return
        self.add(Step(component, release, modules, missing, "missing in GitHub Packages", tag))

    def snapshot_reason(self, component: Component, modules: list[Module], version: str) -> str | None:
        if self.since is None:
            return "every snapshot"
        files = [f"{component.paths[0]}/pom.xml", *component.publish]
        # The aggregator is a published module too; its directory holds modules that are not published.
        nested = [p for p in component.publish if any(o != p and o.startswith(p + "/") for o in component.publish)]
        files = [f for f in files if f not in nested]
        changed = self.repo.git("diff", "--name-only", f"{self.since}..HEAD", "--", *files).split("\n")[0]
        if changed:
            return f"changed since {self.since[:8]}: {changed}"
        if not all(self.registry.has_snapshot(m, version) for m in modules):
            return "missing in GitHub Packages"
        return None

    def unresolved(self, component: Component) -> str | None:
        """A snapshot that the component needs and that this commit cannot build."""
        for key, value in self.snapshot_references(component).items():
            dependency = self.repo.components[key]
            if value != self.repo.version(dependency):
                return f"{component.tag} references {dependency.tag} {value}, but the reactor holds " \
                       f"{self.repo.version(dependency)}"
            if found := self.unresolved(dependency):
                return found
        return None

    def build_dependencies(self, component: Component) -> None:
        """Snapshots are resolved only from the local repository, so a referenced snapshot is built first."""
        for key, value in self.snapshot_references(component).items():
            step = self.step_of(key)
            if step is None or step.version != value:
                dependency = self.repo.components[key]
                self.build_dependencies(dependency)
                self.add(Step(dependency, value, self.modules(dependency), [], f"needed by {component.tag}"))

    def plan_snapshot(self, component: Component) -> None:
        version = self.repo.version(component)
        if not versions.is_snapshot(version):
            return
        modules = self.modules(component)
        reason = self.snapshot_reason(component, modules, version)
        if reason is None:
            return
        if waiting := self.unresolved(component):
            self.notes.append(f"{component.tag} {version} waits for versions.yml (follow): {waiting}")
            return
        self.build_dependencies(component)
        self.add(Step(component, version, modules, modules, reason))

    def plan(self) -> list[Step]:
        components = self.ordered()
        for plan_component in (self.plan_release, self.plan_snapshot):
            for component in components:
                try:
                    plan_component(component)
                except RegistryError as error:
                    self.errors.append(str(error))
        return self.steps


class Publisher:
    def __init__(self, root: Path, url: str, run=subprocess.run):
        self.root = root
        self.repository = f"{PACKAGES_ID}::{url}"
        self.run = run

    def maven(self, directory: Path, component: Component, modules: list[Module], *arguments: str) -> None:
        names = ",".join(f":{m.artifact}" for m in modules)
        self.run(["./mvnw", "-B", "-ntp", "-f", f"{component.paths[0]}/pom.xml", "-pl", names, *arguments],
                 cwd=directory, check=True)

    def publish(self, step: Step) -> None:
        if step.tag is None:
            self.build(step, self.root)
            return
        with tempfile.TemporaryDirectory(prefix="release-", dir=os.environ.get("RUNNER_TEMP")) as directory:
            tree = Path(directory) / "tree"
            self.run(["git", "worktree", "add", "--quiet", "--detach", str(tree), step.tag], cwd=self.root, check=True)
            try:
                self.build(step, tree)
            finally:
                self.run(["git", "worktree", "remove", "--force", str(tree)], cwd=self.root, check=True)

    def build(self, step: Step, directory: Path) -> None:
        if not step.deploy:
            self.maven(directory, step.component, step.modules, "-am", "-U", "-DskipTests", "install")
            return
        self.maven(directory, step.component, step.modules, "-am", "-U", "install")
        # The upload starts only after the whole component is green, and it touches only what is missing.
        self.maven(directory, step.component, step.deploy, "-DskipTests",
                   f"-DaltDeploymentRepository={self.repository}", "deploy")

    def publish_all(self, steps: list[Step]) -> list[Step]:
        """A failed component stops only the components that need it. Returns the steps that were not finished."""
        failed: list[Step] = []
        for step in steps:
            if any(n in failed for n in step.needs):
                print(f"::error::{step.component.tag} {step.version} is not published: a dependency failed", flush=True)
                failed.append(step)
                continue
            print(f"::group::{step}", flush=True)
            try:
                self.publish(step)
            except subprocess.CalledProcessError as error:
                failed.append(step)
                print("::endgroup::", flush=True)
                print(f"::error::{step.component.tag} {step.version} failed (exit code {error.returncode})", flush=True)
            else:
                print("::endgroup::", flush=True)
        return failed


def main(argv: list[str] | None = None, registry: Registry | None = None, run=subprocess.run) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--root", type=Path, default=Path("."), help="root of the repository")
    parser.add_argument("--config", type=Path, help="components.json (default: next to this script)")
    parser.add_argument("--since", help="publish the snapshots changed since this commit (default: every snapshot)")
    parser.add_argument("--dry-run", action="store_true", help="print the plan, build nothing")
    arguments = parser.parse_args(argv)

    url = os.environ.get("PACKAGES_URL", PACKAGES_URL)
    registry = registry or Registry(url, os.environ.get("GITHUB_ACTOR", ""), os.environ.get("GITHUB_TOKEN", ""))
    repository = Repository(arguments.root.resolve(), arguments.config)
    planner = Planner(repository, registry, arguments.since)
    steps = planner.plan()
    for note in planner.notes:
        print(f"::notice::{note}")
    for error in planner.errors:
        print(f"::error::{error}")
    for step in steps:
        print(f"::notice::{step}")
    if not steps:
        print("nothing to publish")
    sys.stdout.flush()
    failed = [] if arguments.dry_run else Publisher(repository.root, url, run).publish_all(steps)
    return 1 if failed or planner.errors else 0


if __name__ == "__main__":
    sys.exit(main())
