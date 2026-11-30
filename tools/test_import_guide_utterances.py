import hashlib
import json
import tempfile
import unittest
from pathlib import Path

import import_guide_utterances as importer
from test_dialogue_voice_import import vorbis_fixture


class GuideUtteranceImportTest(unittest.TestCase):
    mapping = {"welcome": "start", "games": "games", "travel": "travel",
               "orientation": "orientation", "unavailable": "menu_unavailable",
               "farewell": "farewell"}

    def source(self, path):
        messages = {}
        for key, node in self.mapping.items():
            payload = vorbis_fixture(samples=144000)
            (path / (key + ".ogg")).write_bytes(payload)
            messages[key] = {"nodeId": node, "texts": {"de": "Deutsch " + key, "en": "English " + key},
                             "groundsText": "Mi vemi ti.", "spokenText": "Mi vemi ti.",
                             "fileSha256": hashlib.sha256(payload).hexdigest()}
        (path / "manifest.json").write_text(json.dumps({
            "schemaVersion": 1, "dialogueId": "grounds:lobby-guide", "speakerRole": "guide",
            "utteranceVersion": "v03", "messages": messages}))
        return messages

    def test_each_message_has_one_fixed_sound_and_exact_text_identity(self):
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp)
            self.source(p)
            files = {"unchanged": b"visuals"}
            importer.add_guide_utterances(files, p)
            self.assertEqual(b"visuals", files["unchanged"])
            meta = json.loads(files["assets/dialogue/guide/utterances.json"])
            self.assertEqual(set(self.mapping), set(meta["messages"]))
            sounds = json.loads(files["assets/dialogue/sounds.json"])
            for key, node in self.mapping.items():
                row = meta["messages"][key]
                self.assertEqual(node, row["nodeId"])
                self.assertEqual(3000, row["durationMillis"])
                self.assertEqual(hashlib.sha256(("Deutsch " + key).encode()).hexdigest(),
                                 row["expectedTextSha256"]["de"])
                self.assertEqual([{"name": "dialogue:guide/language/v03/" + key, "stream": False}],
                                 sounds["guide/language/v03/" + key]["sounds"])

    def test_changed_audio_is_rejected_without_partial_mutation(self):
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp)
            self.source(p)
            (p / "games.ogg").write_bytes(vorbis_fixture(samples=48000))
            files = {"unchanged": b"visuals"}
            with self.assertRaises(ValueError):
                importer.add_guide_utterances(files, p)
            self.assertEqual({"unchanged": b"visuals"}, files)

    def test_wrong_node_missing_extra_and_stereo_are_rejected(self):
        for defect in ("node", "missing", "extra", "stereo"):
            with self.subTest(defect=defect), tempfile.TemporaryDirectory() as tmp:
                p = Path(tmp)
                messages = self.source(p)
                if defect == "node":
                    messages["unavailable"]["nodeId"] = "start"
                    raw = json.loads((p / "manifest.json").read_text())
                    raw["messages"] = messages
                    (p / "manifest.json").write_text(json.dumps(raw))
                elif defect == "missing":
                    (p / "welcome.ogg").unlink()
                elif defect == "extra":
                    (p / "extra.ogg").write_bytes(b"unexpected")
                else:
                    payload = vorbis_fixture(channels=2)
                    (p / "welcome.ogg").write_bytes(payload)
                    raw = json.loads((p / "manifest.json").read_text())
                    raw["messages"]["welcome"]["fileSha256"] = hashlib.sha256(payload).hexdigest()
                    (p / "manifest.json").write_text(json.dumps(raw))
                with self.assertRaises(ValueError):
                    importer.add_guide_utterances({}, p)

    def test_sound_collision_is_rejected_without_changing_assets(self):
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp)
            self.source(p)
            files = {"assets/dialogue/sounds.json": b'{"guide/language/v03/welcome":{}}'}
            before = dict(files)
            with self.assertRaises(ValueError):
                importer.add_guide_utterances(files, p)
            self.assertEqual(before, files)


if __name__ == "__main__":
    unittest.main()
