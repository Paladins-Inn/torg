# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Tests of packages.py with a stub of GitHub Packages: python3 -m unittest tools/versions/test_packages.py"""
from __future__ import annotations

import http.server
import io
import json
import subprocess
import sys
import threading
import unittest
from contextlib import redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import packages  # noqa: E402
import versions  # noqa: E402
from test_versions import CONFIG, Fixture, pom  # noqa: E402


class StubRegistry:
    """GitHub Packages holds everything except the modules in ``missing``; ``broken`` modules give no clear answer."""

    def __init__(self, *missing: str, broken: tuple[str, ...] = ()):
        self.missing = missing
        self.broken = broken

    def has_release(self, module: packages.Module, version: str) -> bool:
        if module.artifact in self.broken:
            raise packages.RegistryError(f"no answer about {module.artifact}")
        return f"{module.artifact}:{version}" not in self.missing

    has_snapshot = has_release


class PackagesTest(unittest.TestCase):
    def setUp(self):
        self.fixture = Fixture()
        config = json.loads(json.dumps(CONFIG))
        for key, entry in config["components"].items():
            entry["publish"] = [key]
        config["components"]["lib"]["publish"].append("lib/module")
        self.fixture.config.write_text(json.dumps(config))
        self.fixture.commit("chore: publish")
        self.commands: list[tuple[Path, list[str]]] = []
        self.failing: tuple[str, ...] = ()

    def tearDown(self):
        self.fixture.tmp.cleanup()

    def head(self) -> str:
        return self.fixture.git("rev-parse", "HEAD").strip()

    def run_command(self, command, cwd, check):
        """Runs Git, records Maven."""
        if command[0] == "git":
            return subprocess.run(command, cwd=cwd, check=check, capture_output=True)
        self.commands.append((cwd, command))
        if any(f"{f}/pom.xml" in command for f in self.failing):
            raise subprocess.CalledProcessError(1, command)
        return None

    def publish(self, *missing: str, since: str | None = None, broken: tuple[str, ...] = (), dry: bool = False):
        arguments = ["--root", str(self.fixture.root), "--config", str(self.fixture.config)]
        arguments += ["--since", since] if since else []
        arguments += ["--dry-run"] if dry else []
        self.commands = []
        output = io.StringIO()
        with redirect_stdout(output):
            code = packages.main(arguments, registry=StubRegistry(*missing, broken=broken), run=self.run_command)
        return code, output.getvalue()

    def maven(self) -> list[str]:
        return [" ".join(c[3:]) for _, c in self.commands]

    def test_nothing_is_built_when_every_release_is_published(self):
        self.assertEqual(self.publish(since=self.head()), (0, "nothing to publish\n"))
        self.assertEqual(self.commands, [])

    def test_only_the_missing_modules_of_a_release_are_uploaded_after_a_green_build_of_its_tag(self):
        self.fixture.write("lib/later.txt", "SYN")
        self.fixture.commit("docs(lib): later")
        code, output = self.publish("lib-module:1.0.0", since=self.head())
        self.assertEqual(code, 0)
        self.assertIn("lib 1.0.0 from lib/v1.0.0: publish lib-module (missing in GitHub Packages)", output)
        build, deploy = self.maven()
        self.assertEqual(build, "-f lib/pom.xml -pl :lib,:lib-module -am -U install")
        self.assertTrue(deploy.startswith("-f lib/pom.xml -pl :lib-module -DskipTests -DaltDeploymentRepository="))
        self.assertTrue(deploy.endswith(" deploy"))
        self.assertNotEqual(self.commands[0][0], self.fixture.root, "the build runs in a tree of the tag")
        self.assertEqual(len(self.fixture.git("worktree", "list").splitlines()), 1, "the tree is removed")

    def test_a_release_without_its_tag_is_built_from_the_current_commit(self):
        self.fixture.git("tag", "-d", "lib/v1.0.0")
        code, output = self.publish("lib:1.0.0", "lib-module:1.0.0", since=self.head())
        self.assertEqual(code, 0)
        self.assertIn("lib 1.0.0 from the current commit: publish lib, lib-module", output)
        self.assertEqual({cwd for cwd, _ in self.commands}, {self.fixture.root.resolve()})

    def test_a_release_whose_version_has_moved_on_is_still_published_from_its_tag(self):
        f = self.fixture
        f.write("lib/pom.xml", versions.set_project_version(f.read("lib/pom.xml"), "1.0.1-SNAPSHOT"))
        f.commit("build: snapshot")
        code, output = self.publish("lib:1.0.0", since=self.head())
        self.assertEqual(code, 0)
        self.assertIn("lib 1.0.0 from lib/v1.0.0: publish lib (", output)
        f.git("tag", "-d", "lib/v1.0.0")
        code, output = self.publish("lib:1.0.0", since=self.head())
        self.assertEqual(code, 1)
        self.assertIn("::error::lib 1.0.0 has no tag", output)

    def test_the_consumers_of_a_replaced_snapshot_wait_and_the_release_is_published(self):
        """The merge commit of a release: the consumer names the old snapshot until follow moves it."""
        f = self.fixture
        f.run("use-snapshot", "app", "lib")
        f.commit("build(app): use the snapshot of lib")
        f.write("lib/pom.xml", versions.set_project_version(f.read("lib/pom.xml"), "1.1.0"))
        f.manifest(**{**f.manifests(), "lib": "1.1.0"})
        f.commit("chore(main): release lib 1.1.0")
        code, output = self.publish("lib:1.1.0", "app:1.0.1-SNAPSHOT", since=self.head())
        self.assertEqual(code, 0)
        self.assertIn("::notice::app 1.0.1-SNAPSHOT waits for versions.yml (follow): app references lib "
                      "1.0.1-SNAPSHOT, but the reactor holds 1.1.0", output)
        self.assertEqual([c.split()[1] for c in self.maven()], ["lib/pom.xml", "lib/pom.xml"])

        f.git("tag", "lib/v1.1.0")
        f.run("follow")
        merge = self.head()
        f.commit("deps: use the new releases of the dependencies")
        code, output = self.publish(since=merge)
        self.assertEqual((code, [c.split()[1] for c in self.maven()]), (0, ["app/pom.xml", "app/pom.xml"]))

    def test_changed_snapshots_are_published_and_unchanged_ones_are_not(self):
        f = self.fixture
        f.write("lib/module/A.java", "SYN")
        f.commit("fix(lib): repair")
        f.run("snapshot")
        f.commit("build: snapshot")
        before = self.head()
        self.assertEqual(self.publish(since=before)[1], "nothing to publish\n")
        self.assertIn("lib 1.0.1-SNAPSHOT from the current commit: publish lib", self.publish(since=f"{before}~1")[1])
        self.assertIn("(every snapshot)", self.publish(dry=True)[1])
        self.assertEqual(self.commands, [], "a dry run builds nothing")
        self.assertIn("(every snapshot)", self.publish(since="0" * 40)[1], "an unknown commit proves nothing")
        self.assertIn("(missing in GitHub Packages)", self.publish("lib:1.0.1-SNAPSHOT", since=before)[1])

    def test_a_snapshot_needed_by_a_changed_consumer_is_built_first_but_not_uploaded(self):
        f = self.fixture
        f.run("use-snapshot", "app", "lib")
        f.commit("build(app): use the snapshot of lib")
        before = self.head()
        f.write("app/A.java", "SYN")
        f.commit("fix(app): repair")
        code, output = self.publish(since=before)
        self.assertEqual(code, 0)
        self.assertIn("lib 1.0.1-SNAPSHOT from the current commit: build only (needed by app)", output)
        self.assertEqual(self.maven()[0], "-f lib/pom.xml -pl :lib,:lib-module -am -U -DskipTests install")
        self.assertEqual([c.split()[1] for c in self.maven()], ["lib/pom.xml", "app/pom.xml", "app/pom.xml"])

    def test_a_release_with_a_snapshot_reference_is_an_error(self):
        f = self.fixture
        f.write("app/pom.xml", versions.set_property(f.read("app/pom.xml"), "lib.version", "1.0.1-SNAPSHOT"))
        f.release("app", "1.1.0")
        code, output = self.publish("app:1.1.0", since=self.head())
        self.assertEqual(code, 1)
        self.assertIn("::error::the release app 1.1.0 references snapshots: lib 1.0.1-SNAPSHOT", output)

    def test_a_failed_component_stops_only_its_consumers(self):
        self.failing = ("lib",)
        code, output = self.publish("lib:1.0.0", "app:1.0.0", "data:1.0.0", since=self.head())
        self.assertEqual(code, 1)
        self.assertIn("::error::lib 1.0.0 failed (exit code 1)", output)
        self.assertIn("::error::app 1.0.0 is not published: a dependency failed", output)
        self.assertEqual([c.split()[1] for c in self.maven()], ["lib/pom.xml", "data/pom.xml", "data/pom.xml"])
        self.assertEqual(len(self.fixture.git("worktree", "list").splitlines()), 1)

    def test_an_unclear_answer_about_one_component_does_not_stop_the_others(self):
        code, output = self.publish("app:1.0.0", since=self.head(), broken=("data",))
        self.assertEqual(code, 1)
        self.assertIn("::error::no answer about data", output)
        self.assertEqual([c.split()[1] for c in self.maven()], ["app/pom.xml", "app/pom.xml"])

    def test_a_new_component_and_a_module_younger_than_the_release_need_no_release(self):
        f = self.fixture
        config = json.loads(f.config.read_text())
        config["components"]["news"] = {"tag": "news", "paths": ["news"], "artifacts": ["syn:news"], "publish": ["news"]}
        config["components"]["lib"]["publish"].append("lib/young")
        f.config.write_text(json.dumps(config))
        f.write("news/pom.xml", pom("news", "0.1.0-SNAPSHOT", parent="1.0.0"))
        f.write("lib/young/pom.xml", pom("young", "1.0.0"))
        f.manifest(**f.manifests(), news="0.1.0-SNAPSHOT")
        f.commit("feat: young")
        self.assertEqual(self.publish("young:1.0.0", since=self.head()), (0, "nothing to publish\n"))


class RegistryTest(unittest.TestCase):
    def setUp(self):
        answers = self.answers = {}
        requests = self.requests = []

        class Handler(http.server.BaseHTTPRequestHandler):
            def do_GET(self):
                requests.append((self.path, self.headers["Authorization"]))
                queue = answers.get(self.path.rsplit("/", 1)[1], [404])
                self.send_response(queue.pop(0) if len(queue) > 1 else queue[0])
                self.send_header("Content-Length", "0")
                self.end_headers()

            def log_message(self, *args):
                pass

        self.server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        threading.Thread(target=self.server.serve_forever, daemon=True).start()
        self.registry = packages.Registry(f"http://127.0.0.1:{self.server.server_port}/base", "syn", "t", 3, 0)
        self.jar = packages.Module("a", "syn.group", "a", "jar")

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()

    def test_a_release_needs_its_pom_and_its_jar(self):
        self.assertFalse(self.registry.has_release(self.jar, "1.0.0"))
        self.answers.update({"a-1.0.0.pom": [302], "a-1.0.0.jar": [200]})
        self.assertTrue(self.registry.has_release(self.jar, "1.0.0"))
        self.assertEqual(self.requests[-1], ("/base/syn/group/a/1.0.0/a-1.0.0.jar", "Basic c3luOnQ="))
        self.answers["a-1.0.0.jar"] = [404]
        with self.assertRaisesRegex(packages.RegistryError, "holds only pom of a 1.0.0"):
            self.registry.has_release(self.jar, "1.0.0")
        self.assertTrue(self.registry.has_release(packages.Module("a", "syn.group", "a", "pom"), "1.0.0"))

    def test_an_error_is_tried_again_and_never_counts_as_missing(self):
        self.answers["maven-metadata.xml"] = [503, 503, 200]
        self.assertTrue(self.registry.has_snapshot(self.jar, "1.0.1-SNAPSHOT"))
        self.answers["maven-metadata.xml"] = [401]
        with self.assertRaisesRegex(packages.RegistryError, "401"):
            self.registry.has_snapshot(self.jar, "1.0.1-SNAPSHOT")
        self.server.shutdown()
        self.server.server_close()
        with self.assertRaises(packages.RegistryError):
            self.registry.has_snapshot(self.jar, "1.0.1-SNAPSHOT")


if __name__ == "__main__":
    unittest.main()
