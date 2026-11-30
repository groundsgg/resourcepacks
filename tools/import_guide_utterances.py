"""Import fixed, content-bound Guide recordings transactionally into a Dialogue payload."""
import hashlib
import json
import re
import struct
from pathlib import Path

import compile_npc_models as npc_compiler

MAPPING = {"welcome": "start", "games": "games", "travel": "travel",
           "orientation": "orientation", "unavailable": "menu_unavailable", "farewell": "farewell"}
METADATA = "assets/dialogue/guide/utterances.json"


def canonical(value):
    return json.dumps(value, sort_keys=True, separators=(",", ":"), ensure_ascii=False).encode()


def digest(value):
    return hashlib.sha256(value).hexdigest()


def add_guide_utterances(files, source):
    source = Path(source)
    expected = {"manifest.json"} | {key + ".ogg" for key in MAPPING}
    if {p.name for p in source.iterdir()} != expected:
        raise ValueError("Guide utterance source must contain the manifest and exactly six OGG clips")
    raw = (source / "manifest.json").read_bytes()
    if len(raw) > 65536:
        raise ValueError("Guide utterance manifest exceeds its size limit")
    manifest = json.loads(raw)
    if (set(manifest) != {"schemaVersion", "dialogueId", "speakerRole", "utteranceVersion", "messages"}
            or manifest["schemaVersion"] != 1 or manifest["dialogueId"] != "grounds:lobby-guide"
            or manifest["speakerRole"] != "guide" or manifest["utteranceVersion"] != "v03"
            or set(manifest["messages"]) != set(MAPPING)):
        raise ValueError("Invalid fixed Guide utterance identity")
    if METADATA in files:
        raise ValueError("Guide utterance metadata already exists")
    sounds_path = "assets/dialogue/sounds.json"
    sounds = json.loads(files.get(sounds_path, b"{}"))
    additions, messages = {}, {}
    for key, node in MAPPING.items():
        row = manifest["messages"][key]
        if (set(row) != {"nodeId", "texts", "groundsText", "spokenText", "fileSha256"}
                or row["nodeId"] != node or set(row["texts"]) != {"de", "en"}):
            raise ValueError("Invalid Guide utterance message mapping: " + key)
        for text in [row["groundsText"], row["spokenText"], *row["texts"].values()]:
            if not isinstance(text, str) or not text.strip() or len(text) > 4096:
                raise ValueError("Invalid Guide utterance text: " + key)
        payload = (source / (key + ".ogg")).read_bytes()
        if not 1 <= len(payload) <= 2 * 1024 * 1024 or digest(payload) != row["fileSha256"]:
            raise ValueError("Guide utterance checksum or size mismatch: " + key)
        duration = npc_compiler.vorbis_duration_millis(payload)
        first_packet = 27 + payload[26]
        if payload[first_packet:first_packet + 7] != b"\x01vorbis":
            raise ValueError("Missing Guide Vorbis identification packet: " + key)
        _, channels, _ = struct.unpack_from("<IBI", payload, first_packet + 7)
        if channels != 1 or not 250 <= duration <= 30000:
            raise ValueError("Guide utterance must be mono and within 250-30000ms: " + key)
        path = "guide/language/v03/" + key
        relative = "assets/dialogue/sounds/" + path + ".ogg"
        if relative in files or path in sounds:
            raise ValueError("Guide utterance sound already exists: " + key)
        additions[relative] = payload
        sounds[path] = {"sounds": [{"name": "dialogue:" + path, "stream": False}]}
        messages[key] = {"nodeId": node, "textKey": key, "groundsText": row["groundsText"],
                         "spokenText": row["spokenText"], "soundEvent": "dialogue:" + path,
                         "fileSha256": digest(payload), "durationMillis": duration,
                         "expectedTextSha256": {locale: digest(text.encode())
                                               for locale, text in row["texts"].items()}}
    additions[METADATA] = canonical({"schemaVersion": 1, "dialogueId": manifest["dialogueId"],
                                    "speakerRole": manifest["speakerRole"],
                                    "utteranceVersion": manifest["utteranceVersion"], "messages": messages})
    additions[sounds_path] = canonical(sounds)
    files.update(additions)
