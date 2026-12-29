# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Tests of systems.py: python3 -m unittest tools/versions/test_systems.py"""
from __future__ import annotations

import io
import sys
import unittest
from contextlib import redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import systems  # noqa: E402
from test_versions import RELEASE_PLEASE, SYSTEMS, Fixture  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]


class SystemsTest(unittest.TestCase):
    def setUp(self):
        self.fixture = Fixture()
        self.since = self.fixture.git("rev-parse", "HEAD").strip()

    def tearDown(self):
        self.fixture.tmp.cleanup()

    def affected_by(self, *paths: str) -> set[str]:
        for path in paths:
            self.fixture.write(path, "SYN change")
        self.fixture.commit("feat: change")
        return self.names(self.since)

    def names(self, since: str) -> set[str]:
        return {system for system, answer in systems.affected(self.fixture.root, since).items() if answer}

    def test_a_change_of_a_component_affects_only_its_system(self):
        for system, keys in SYSTEMS.items():
            for key in keys:
                with self.subTest(component=key):
                    self.since = self.fixture.git("rev-parse", "HEAD").strip()
                    self.assertEqual({system}, self.affected_by(f"{key}/src/syn-{key}.txt"))

    def test_the_configuration_and_the_manifest_belong_to_their_system(self):
        for system in SYSTEMS:
            with self.subTest(system=system):
                self.since = self.fixture.git("rev-parse", "HEAD").strip()
                self.fixture.write(f"{RELEASE_PLEASE}/{system}-manifest.json", '{"syn": "9.9.9"}')
                self.fixture.commit("chore: manifest")
                self.assertEqual({system}, self.names(self.since))

    def test_other_files_affect_no_system(self):
        key = next(iter(SYSTEMS.values()))[0]
        self.assertEqual(set(), self.affected_by("docs/syn.adoc", f"{key}-other/syn.txt", "syn.md"))

    def test_an_unchanged_main_affects_no_system(self):
        self.assertEqual(set(), self.names(self.since))

    def test_the_workflows_affect_every_system(self):
        for path in systems.EVERY_SYSTEM:
            with self.subTest(path=path):
                self.since = self.fixture.git("rev-parse", "HEAD").strip()
                self.assertEqual(set(SYSTEMS), self.affected_by(path))

    def test_without_a_known_commit_every_system_is_affected(self):
        self.assertEqual(set(SYSTEMS), self.names(""))
        self.assertEqual(set(SYSTEMS), self.names("0" * 40))

    def test_a_deleted_and_a_moved_file_count_for_both_places(self):
        first, second = (keys[0] for keys in list(SYSTEMS.values())[:2])
        self.fixture.write(f"{first}/syn.txt", "SYN text that Git would find again after a move")
        self.fixture.commit("feat: file")
        self.since = self.fixture.git("rev-parse", "HEAD").strip()
        self.fixture.git("mv", f"{first}/syn.txt", f"{second}/syn.txt")
        self.fixture.commit("feat: move")
        self.assertEqual(set(list(SYSTEMS)[:2]), self.names(self.since))

    def test_the_command_prints_an_answer_for_each_system(self):
        output = io.StringIO()
        with redirect_stdout(output):
            self.assertEqual(0, systems.main(["--since", self.since], self.fixture.root))
        self.assertEqual({f"{system}=false" for system in SYSTEMS}, set(output.getvalue().split()))

    def test_the_workflow_asks_for_every_system_of_the_repository(self):
        workflow = (ROOT / ".github/workflows/release-please.yml").read_text()
        names = systems.affected(ROOT, "")
        self.assertEqual({"shared", "codex", "dcis", "cen"}, set(names))
        for system in names:
            self.assertIn(f"if: needs.scope.outputs.{system} == 'true'", workflow)
            self.assertIn(f"{system}: ${{{{ steps.systems.outputs.{system} }}}}", workflow)


if __name__ == "__main__":
    unittest.main()
