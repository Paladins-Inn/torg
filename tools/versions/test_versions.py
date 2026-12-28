# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Tests of versions.py against a temporary Git repository: python3 -m unittest tools/versions/test_versions.py"""
from __future__ import annotations

import io
import json
import subprocess
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import versions  # noqa: E402

POM = """<?xml version="1.0" encoding="UTF-8"?>
<!-- SYN fixture: {artifact} -->
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
{parent}  <groupId>syn</groupId>
  <artifactId>{artifact}</artifactId>
  <packaging>pom</packaging>
  <version>{version}</version>
  <properties>
{properties}    <unrelated.version>9.9.9</unrelated.version>
  </properties>
  <dependencies>
    <dependency>
      <groupId>other</groupId>
      <artifactId>other</artifactId>
      <version>{version}</version>
    </dependency>
  </dependencies>
</project>
"""

MODULE = """<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <parent>
    <groupId>syn</groupId>
    <artifactId>lib</artifactId>
    <version>1.0.0</version>
  </parent>
  <artifactId>lib-module</artifactId>
</project>
"""

CONFIG = {
    "components": {
        "parent": {"tag": "parent", "paths": ["parent"], "artifacts": ["syn:parent"],
                   "references": [{"file": "lib/pom.xml", "kind": "parent"}, {"file": "app/pom.xml", "kind": "parent"},
                                  {"file": "data/pom.xml", "kind": "parent"}]},
        "lib": {"tag": "lib", "paths": ["lib"], "artifacts": ["syn:lib"],
                "versionFiles": ["lib/lib-version.properties"],
                "ownProperties": [{"file": "lib/pom.xml", "name": "self.version"}],
                "references": [{"file": "app/pom.xml", "kind": "property", "name": "lib.version"}]},
        "app": {"tag": "app", "paths": ["app"], "artifacts": ["syn:app"], "changeExclude": ["app/theme"]},
        "schema": {"tag": "schema", "paths": ["schema"], "artifacts": ["syn:schema"], "schema": True,
                   "references": [{"file": "data/pom.xml", "kind": "property", "name": "schema.version",
                                   "range": "schema.versions"},
                                  {"file": "app/pom.xml", "kind": "property", "name": "schema.version"}]},
        "data": {"tag": "data", "paths": ["data"], "artifacts": ["syn:data"]},
    }
}

RELEASE_PLEASE = ".github/release-please"
# Each system has a configuration and a manifest of release-please of its own.
SYSTEMS = {"shared": ["parent", "lib"], "news": ["app", "schema", "data"]}
ROOT = Path(__file__).resolve().parents[2]


def pom(artifact: str, version: str, parent: str | None = None, **properties: str) -> str:
    parent_block = (f"  <parent>\n    <groupId>syn</groupId>\n    <artifactId>parent</artifactId>\n"
                    f"    <version>{parent}</version>\n  </parent>\n") if parent else ""
    props = "".join(f"    <{name.replace('_', '.')}>{value}</{name.replace('_', '.')}>\n"
                    for name, value in properties.items())
    return POM.format(artifact=artifact, version=version, parent=parent_block, properties=props)


class Fixture:
    """A Git repository with released components: parent 1.0.0, lib 1.0.0, app 1.0.0, schema 1.0.0, data 1.0.0."""

    def __init__(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.config = self.root / "components.json"
        self.config.write_text(json.dumps(CONFIG))
        self.git("init", "-q", "-b", "main")
        self.git("config", "user.email", "syn@example.org")
        self.git("config", "user.name", "SYN")
        self.write("parent/pom.xml", pom("parent", "1.0.0"))
        self.write("lib/pom.xml", pom("lib", "1.0.0", parent="1.0.0", self_version="1.0.0"))
        self.write("lib/module/pom.xml", MODULE)
        self.write("lib/lib-version.properties", "# SYN\nlib.version=1.0.0\n")
        self.write("app/pom.xml", pom("app", "1.0.0", parent="1.0.0", lib_version="1.0.0",
                                      schema_version="1.0.0"))
        self.write("app/theme/theme.txt", "SYN theme")
        self.write("schema/pom.xml", pom("schema", "1.0.0", parent="1.0.0"))
        self.write("data/pom.xml", pom("data", "1.0.0", parent="1.0.0", schema_version="1.0.0",
                                       schema_versions="[1.0.0,1.1.0)"))
        for system, keys in SYSTEMS.items():
            self.write(f"{RELEASE_PLEASE}/{system}-config.json", json.dumps(
                {"label": f"autorelease: pending,system: {system}",
                 "packages": {key: {"component": key} for key in keys}}))
        self.manifest(parent="1.0.0", lib="1.0.0", app="1.0.0", schema="1.0.0", data="1.0.0")
        self.commit("chore(main): release all 1.0.0")
        for tag in ("parent", "lib", "app", "schema", "data"):
            self.git("tag", f"{tag}/v1.0.0")

    def git(self, *args: str) -> str:
        return subprocess.run(["git", *args], cwd=self.root, check=True, capture_output=True, text=True).stdout

    def write(self, path: str, text: str) -> None:
        (self.root / path).parent.mkdir(parents=True, exist_ok=True)
        (self.root / path).write_text(text)

    def read(self, path: str) -> str:
        return (self.root / path).read_text()

    def manifest(self, **versions_by_key: str) -> None:
        """Writes the manifest of every system; an unknown component belongs to the system shared."""
        for system, keys in SYSTEMS.items():
            self.write(f"{RELEASE_PLEASE}/{system}-manifest.json", json.dumps(
                {key: version for key, version in versions_by_key.items()
                 if key in keys or system == "shared" and key not in SYSTEMS["news"]}))

    def manifests(self) -> dict[str, str]:
        return {key: version for system in SYSTEMS
                for key, version in json.loads(self.read(f"{RELEASE_PLEASE}/{system}-manifest.json")).items()}

    def commit(self, message: str) -> None:
        self.git("add", "-A")
        self.git("commit", "-q", "--allow-empty", "-m", message)

    def release(self, key: str, version: str) -> None:
        """What release-please does: the release version in the POM and the manifest, a release commit, a tag."""
        data = self.manifests()
        text = self.read(f"{key}/pom.xml")
        self.write(f"{key}/pom.xml", versions.set_project_version(text, version))
        data[key] = version
        self.manifest(**data)
        self.commit(f"chore(main): release {key} {version}")
        self.git("tag", f"{key}/v{version}")

    def run(self, *args: str) -> tuple[int, str]:
        output = io.StringIO()
        with redirect_stdout(output):
            code = versions.main(["--root", str(self.root), "--config", str(self.config), *args])
        return code, output.getvalue()

    def version(self, key: str) -> str:
        return versions.project_version(self.read(f"{key}/pom.xml"))

    def property(self, path: str, name: str) -> str:
        return versions.property_value(self.read(path), name)


class VersionFunctionsTest(unittest.TestCase):
    def test_next_snapshot_raises_the_patch(self):
        self.assertEqual(versions.next_snapshot("4.0.1"), "4.0.2-SNAPSHOT")

    def test_compatible_spans_the_current_and_the_next_minor_version(self):
        self.assertTrue(versions.compatible("4.0.0", "4.0.7"))
        self.assertTrue(versions.compatible("4.0.3", "4.1.0"))
        self.assertFalse(versions.compatible("4.0.0", "4.2.0"))
        self.assertFalse(versions.compatible("4.0.0", "5.0.0"))
        self.assertEqual(versions.schema_range("4.1.2"), "[4.1.0,4.3.0)")

    def test_invalid_versions_are_refused(self):
        with self.assertRaises(versions.VersionError):
            versions.parse("[4.0.0,4.1.0)")

    def test_the_project_version_after_the_packaging_is_found_and_dependencies_stay(self):
        text = pom("lib", "1.0.0", parent="1.0.0")
        changed = versions.set_project_version(text, "1.0.1-SNAPSHOT")
        self.assertEqual(versions.project_version(changed), "1.0.1-SNAPSHOT")
        self.assertEqual(versions.parent_coordinates(changed)[2], "1.0.0")
        self.assertIn("<artifactId>other</artifactId>\n      <version>1.0.0</version>", changed)
        self.assertIn("<!-- SYN fixture: lib -->", changed)

    def test_missing_elements_are_reported(self):
        bare = '<project xmlns="http://maven.apache.org/POM/4.0.0"><artifactId>x</artifactId></project>'
        with self.assertRaises(versions.VersionError):
            versions.set_project_version(bare, "1.0.0")
        with self.assertRaises(versions.VersionError):
            versions.set_parent_version(bare, "1.0.0")
        with self.assertRaises(versions.VersionError):
            versions.set_property(bare, "a.version", "1.0.0")
        with self.assertRaises(versions.VersionError):
            versions.set_property(pom("x", "1.0.0"), "missing.version", "1.0.0")
        with self.assertRaises(versions.VersionError):
            versions.set_version_file("# nothing\n", "1.0.0")
        late = ('<project xmlns="http://maven.apache.org/POM/4.0.0"><artifactId>x</artifactId><properties/>'
                '<version>1.0.0</version></project>')
        with self.assertRaises(versions.VersionError):
            versions.set_project_version(late, "1.0.1")
        without_version = ('<project xmlns="http://maven.apache.org/POM/4.0.0"><parent><artifactId>p</artifactId>'
                           '</parent><artifactId>x</artifactId></project>')
        with self.assertRaises(versions.VersionError):
            versions.set_parent_version(without_version, "1.0.1")
        self.assertIsNone(versions.property_value(bare, "a.version"))
        self.assertIsNone(versions.parent_coordinates(bare))


class CommandsTest(unittest.TestCase):
    def setUp(self):
        self.fixture = Fixture()

    def tearDown(self):
        self.fixture.tmp.cleanup()

    def test_a_new_component_keeps_its_snapshot_until_its_first_release(self):
        f = self.fixture
        f.write("news/pom.xml", pom("news", "0.1.0-SNAPSHOT", parent="1.0.0"))
        data = f.manifests()
        data["news"] = "0.1.0-SNAPSHOT"
        f.manifest(**data)
        config = json.loads(f.config.read_text())
        config["components"]["news"] = {"tag": "news", "paths": ["news"], "artifacts": ["syn:news"]}
        f.config.write_text(json.dumps(config))
        f.commit("feat(news): add the news")
        self.assertEqual(f.run("snapshot"), (0, "nothing to change\n"))
        self.assertEqual(f.version("news"), "0.1.0-SNAPSHOT")

    def test_only_release_relevant_commits_start_a_snapshot(self):
        f = self.fixture
        f.write("lib/README.md", "SYN docs")
        f.commit("docs(lib): describe the library")
        f.write("app/theme/theme.txt", "SYN theme 2")
        f.commit("fix(app): the excluded theme changes")
        self.assertEqual(f.run("snapshot"), (0, "nothing to change\n"))

        f.write("lib/Lib.java", "SYN code")
        f.commit("fix(lib): repair the library")
        code, output = f.run("snapshot")
        self.assertEqual(code, 0)
        self.assertIn("lib: 1.0.0 -> 1.0.1-SNAPSHOT", output)
        self.assertEqual(f.version("lib"), "1.0.1-SNAPSHOT")
        self.assertIn("lib.version=1.0.1-SNAPSHOT", f.read("lib/lib-version.properties"))
        self.assertEqual(versions.parent_coordinates(f.read("lib/module/pom.xml"))[2], "1.0.1-SNAPSHOT")
        self.assertEqual(f.property("lib/pom.xml", "self.version"), "1.0.1-SNAPSHOT")
        self.assertEqual(f.version("app"), "1.0.0", "a snapshot of a dependency changes no consumer")
        self.assertEqual(f.run("snapshot")[1], "nothing to change\n", "a snapshot is not moved again")

    def test_breaking_changes_and_feat_count(self):
        f = self.fixture
        f.write("data/x.txt", "SYN")
        f.commit("refactor(data)!: drop a column")
        f.write("schema/x.txt", "SYN")
        f.commit("chore(schema): tidy\n\nBREAKING CHANGE: renamed")
        f.run("snapshot")
        self.assertEqual(f.version("data"), "1.0.1-SNAPSHOT")
        self.assertEqual(f.version("schema"), "1.0.1-SNAPSHOT")

    def test_a_dependency_release_moves_the_consumer_to_the_release_and_to_a_snapshot(self):
        f = self.fixture
        f.write("lib/Lib.java", "SYN code")
        f.commit("feat(lib): new function")
        f.run("snapshot")
        f.release("lib", "1.1.0")

        code, output = f.run("follow")
        self.assertEqual(code, 0)
        self.assertEqual(f.property("app/pom.xml", "lib.version"), "1.1.0")
        self.assertEqual(f.version("app"), "1.0.1-SNAPSHOT")
        self.assertIn("references changed since the release", output)
        self.assertEqual(f.run("follow")[1], "nothing to change\n")

    def test_a_snapshot_used_on_purpose_stays_until_the_release(self):
        f = self.fixture
        code, output = f.run("use-snapshot", "app", "lib")
        self.assertEqual(code, 0)
        self.assertEqual(f.version("lib"), "1.0.1-SNAPSHOT")
        self.assertEqual(f.property("app/pom.xml", "lib.version"), "1.0.1-SNAPSHOT")
        self.assertEqual(f.version("app"), "1.0.1-SNAPSHOT")
        f.commit("build(app): use the snapshot of lib")

        self.assertEqual(f.run("follow")[1], "nothing to change\n")
        self.assertEqual(f.run("guard", "app")[0], 1)
        f.release("lib", "1.0.1")
        f.run("follow")
        self.assertEqual(f.property("app/pom.xml", "lib.version"), "1.0.1")
        self.assertEqual(f.run("guard", "app")[0], 0)

    def test_use_snapshot_needs_a_reference(self):
        with self.assertRaises(versions.VersionError):
            self.fixture.run("use-snapshot", "lib", "data")

    def test_a_schema_release_inside_the_range_changes_no_consumer(self):
        f = self.fixture
        f.release("schema", "1.1.0")
        self.assertEqual(f.run("follow")[1], "nothing to change\n")
        f.release("schema", "1.2.0")
        f.run("follow")
        self.assertEqual(f.property("data/pom.xml", "schema.version"), "1.2.0")
        self.assertEqual(f.property("data/pom.xml", "schema.versions"), "[1.2.0,1.4.0)")
        self.assertEqual(f.version("data"), "1.0.1-SNAPSHOT")
        self.assertEqual(f.property("app/pom.xml", "schema.version"), "1.2.0")

    def test_reconcile_resets_unchanged_components_and_points_to_releases(self):
        f = self.fixture
        for key in ("parent", "lib", "app"):
            text = f.read(f"{key}/pom.xml")
            f.write(f"{key}/pom.xml", versions.set_project_version(text, "1.0.1-SNAPSHOT"))
        f.write("app/pom.xml", versions.set_property(versions.set_parent_version(f.read("app/pom.xml"),
                                                                                 "1.0.1-SNAPSHOT"),
                                                     "lib.version", "1.0.1-SNAPSHOT"))
        f.commit("chore(main): release all 1.0.1-SNAPSHOT")
        f.write("app/App.java", "SYN")
        f.commit("feat(app): a feature")

        code, output = f.run("reconcile")
        self.assertEqual(code, 0)
        self.assertEqual(f.version("parent"), "1.0.0")
        self.assertEqual(f.version("lib"), "1.0.0")
        self.assertEqual(f.version("app"), "1.0.1-SNAPSHOT", "app has a feature since its release")
        self.assertEqual(versions.parent_coordinates(f.read("app/pom.xml"))[2], "1.0.0")
        self.assertEqual(f.property("app/pom.xml", "lib.version"), "1.0.0")
        self.assertIn("no change since parent/v1.0.0", output)

    def test_a_snapshot_reference_at_the_release_tag_pinned_nothing(self):
        f = self.fixture
        f.write("app/pom.xml", versions.set_property(f.read("app/pom.xml"), "lib.version", "1.0.1-SNAPSHOT"))
        f.write("lib/pom.xml", versions.set_project_version(f.read("lib/pom.xml"), "1.0.1-SNAPSHOT"))
        f.release("app", "1.0.1")
        f.run("reconcile")
        self.assertEqual(f.property("app/pom.xml", "lib.version"), "1.0.0")
        self.assertEqual(f.version("lib"), "1.0.0")
        self.assertEqual(f.version("app"), "1.0.1", "the old release on a snapshot is no change of app")

    def test_a_component_without_a_release_tag_counts_as_changed(self):
        f = self.fixture
        f.git("tag", "-d", "data/v1.0.0")
        f.run("snapshot")
        self.assertEqual(f.version("data"), "1.0.1-SNAPSHOT")

    def test_the_dry_run_changes_no_file(self):
        f = self.fixture
        f.write("lib/Lib.java", "SYN code")
        f.commit("fix(lib): repair")
        code, output = f.run("--dry-run", "snapshot")
        self.assertIn("lib: 1.0.0 -> 1.0.1-SNAPSHOT", output)
        self.assertEqual(f.version("lib"), "1.0.0")

    def test_the_guard_names_every_snapshot_reference(self):
        f = self.fixture
        f.write("app/pom.xml", versions.set_parent_version(f.read("app/pom.xml"), "1.0.1-SNAPSHOT"))
        code, output = f.run("guard", "app")
        self.assertEqual(code, 1)
        self.assertIn("app/pom.xml: parent 1.0.1-SNAPSHOT", output)
        self.assertEqual(f.run("guard", "lib")[0], 0)

    def test_components_are_found_by_package_path_or_tag(self):
        repository = versions.Repository(self.fixture.root, self.fixture.config)
        self.assertEqual(repository.component("lib").key, "lib")
        repository.components["lib"].tag = "library"
        self.assertEqual(repository.component("library").key, "lib")
        with self.assertRaises(versions.VersionError):
            repository.component("unknown")

    def test_a_component_in_two_manifests_is_refused(self):
        f = self.fixture
        f.write(f"{RELEASE_PLEASE}/other-manifest.json", json.dumps({"lib": "1.0.0"}))
        with self.assertRaisesRegex(versions.VersionError, "shared-manifest.json: lib|other-manifest.json: lib"):
            f.run("snapshot")

    def test_missing_manifests_are_reported(self):
        for system in SYSTEMS:
            (self.fixture.root / RELEASE_PLEASE / f"{system}-manifest.json").unlink()
        with self.assertRaisesRegex(versions.VersionError, "no manifest"):
            self.fixture.run("snapshot")

    def test_the_labels_of_a_release_pull_request_name_its_system(self):
        f = self.fixture
        self.assertEqual(f.run("labels", "lib"), (0, "autorelease: pending\nsystem: shared\n"))
        self.assertEqual(f.run("labels", "app"), (0, "autorelease: pending\nsystem: news\n"))
        f.write(f"{RELEASE_PLEASE}/news-config.json", json.dumps({"packages": {"app": {"component": "app"}}}))
        self.assertEqual(f.run("labels", "app"), (0, "autorelease: pending\n"))
        with self.assertRaises(versions.VersionError):
            f.run("labels", "unknown")

    def test_untagged_names_the_releases_whose_tags_are_missing(self):
        f = self.fixture
        self.assertEqual(f.run("untagged"), (0, ""))
        f.git("tag", "-d", "lib/v1.0.0")
        self.assertEqual(f.run("untagged"), (0, "lib/v1.0.0\n"))
        f.manifest(**{**f.manifests(), "lib": "1.0.0-SNAPSHOT"})
        self.assertEqual(f.run("untagged"), (0, ""), "a new component has no release")


class RepositoryFilesTest(unittest.TestCase):
    """The real files of release-please and components.json fit together."""

    def setUp(self):
        self.configs = {p.name.removesuffix("-config.json"): json.loads(p.read_text())
                        for p in (ROOT / RELEASE_PLEASE).glob("*-config.json")}
        self.repository = versions.Repository(ROOT)

    def test_every_system_has_a_configuration_with_its_label_and_the_same_settings(self):
        self.assertEqual(set(self.configs), {"cen", "codex", "dcis", "shared"})
        settings = [{k: v for k, v in c.items() if k not in ("label", "packages")} for c in self.configs.values()]
        for system, config in self.configs.items():
            self.assertEqual(config["label"], f"autorelease: pending,system: {system}")
        self.assertTrue(all(s == settings[0] for s in settings))

    def test_every_manifest_names_the_packages_of_its_configuration(self):
        for system, config in self.configs.items():
            manifest = json.loads((ROOT / RELEASE_PLEASE / f"{system}-manifest.json").read_text())
            self.assertEqual(set(manifest), set(config["packages"]), system)

    def test_every_component_has_a_release_and_the_same_tag_name(self):
        packages = {k: p["component"] for c in self.configs.values() for k, p in c["packages"].items()}
        for component in self.repository.components.values():
            self.assertEqual(packages.pop(component.key), component.tag)
        self.assertEqual(list(packages.values()), ["keycloak-theme"], "the theme versions itself only")

    def test_every_published_module_exists(self):
        for component in self.repository.components.values():
            self.assertTrue(component.publish, component.key)
            for path in component.publish:
                self.assertTrue((ROOT / path / "pom.xml").is_file(), path)
                self.assertEqual(self.repository.owner(path).key, component.key)


if __name__ == "__main__":
    unittest.main()
