#!/usr/bin/env python3
"""Validate HSK 3.0 clips against the editorial manifest."""
import argparse
from collections import Counter
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import wave
try:
    from .dataset_utils import normalize_answer, tone_marks, length_band
except ImportError:
    from dataset_utils import normalize_answer, tone_marks, length_band
ROOT = Path(__file__).resolve().parents[1]

def require(condition, message):
    if not condition: raise ValueError(message)

def validate(directory, manifest_path=ROOT / "data/manifests/hsk3.json"):
    manifest = json.loads(Path(manifest_path).read_text(encoding="utf-8"))
    data = json.loads((directory / "lessons.json").read_text(encoding="utf-8"))
    report = json.loads((directory / "report.json").read_text(encoding="utf-8"))
    rows = data["lessons"]
    require(len(rows) == data["lesson_count"] == report["exported_lessons"] == 30, "Expected 30 lessons")
    require(data["hsk_version"] == "3.0" and data["source"]["dataset"] == "HSK 3.0", "Wrong HSK source/version")
    require(data["transcript_origin"] == "project_transcription", "Transcription origin must be explicit")
    require(Counter(row["hsk_level"] for row in rows) == {1: 15, 2: 15}, "Expected 15 lessons per level")
    require(len({row["id"] for row in rows}) == 30, "Duplicate IDs")
    require(len({row["answer_normalized"] for row in rows}) == 30, "Duplicate answers")
    expected = {segment["id"]: segment for segment in manifest["segments"]}
    require(set(expected) == {row["id"] for row in rows}, "Manifest IDs disagree")
    total_bytes, total_duration = 0, 0
    for row in rows:
        identifier = row["id"]
        require(re.fullmatch(r"HSK3_L[12]_[A-Z0-9]+_Q\d{2}_T\d{2}", identifier), "Invalid lesson ID")
        for field in ("hsk_level", "transcript", "pinyin_numbered", "exam_code", "question", "turn", "source_reading", "start_seconds", "end_seconds", "review"):
            require(row[field] == expected[identifier][field], f"Manifest field differs: {identifier}/{field}")
        require(row["hsk_version"] == "3.0" and row["review"]["status"] == "approved", "Unapproved clip")
        require(row["source_audio_sha256"] == manifest["source_files"][f"hsk{row['hsk_level']}.mp3"]["sha256"], "Wrong source audio checksum")
        normalized = normalize_answer(row["transcript"])
        require(normalized == row["answer_normalized"], "Normalized answer mismatch")
        require(2 <= len(normalized) == row["character_count"] == len(row["pinyin_numbered"].split()) <= 20, "Character/pinyin alignment failed")
        require(row["pinyin"] == " ".join(tone_marks(s) for s in row["pinyin_numbered"].split()), "Pinyin formatting mismatch")
        require(row["length_band"] == length_band(len(normalized)), "Length band mismatch")
        relative = PurePosixPath(row["audio_url"])
        require(relative.parts == ("audio", f"{identifier}.wav"), "Unsafe audio path")
        path = directory / relative
        require(path.resolve().is_relative_to(directory.resolve()), "Audio escapes dataset directory")
        payload = path.read_bytes()
        require(hashlib.sha256(payload).hexdigest() == row["audio"]["sha256"], f"Audio checksum mismatch: {identifier}")
        require(len(payload) == row["audio"]["byte_size"], "Audio size mismatch")
        with wave.open(str(path), "rb") as audio:
            require(audio.getnchannels() == 1 and audio.getsampwidth() == 2 and audio.getcomptype() == "NONE", "Invalid WAV format")
            require(audio.getframerate() == row["audio"]["sample_rate_hz"] == 24000, "Sample rate mismatch")
            duration = audio.getnframes() / audio.getframerate()
            require(0.5 <= duration <= 12 and abs(duration - (row["end_seconds"] - row["start_seconds"])) < .001, "Clip duration mismatch")
            require(abs(duration - row["audio"]["duration_seconds"]) < .000051, "Reported duration mismatch")
            pcm = audio.readframes(audio.getnframes())
            require(len(pcm) == audio.getnframes() * 2, "Truncated WAV")
            require(hashlib.sha256(pcm).hexdigest() == row["review"].get("verified_pcm_sha256"), "Unverified clip bytes")
        total_bytes += len(payload)
        total_duration += duration
    require(total_bytes == report["audio_bytes"], "Total bytes mismatch")
    require(abs(total_duration - report["total_duration_seconds"]) <= .001, "Total duration mismatch")
    jsonl = [json.loads(line) for line in (directory / "lessons.jsonl").read_text(encoding="utf-8").splitlines()]
    require(jsonl == rows, "JSONL differs from JSON")
    return {"validated_lessons": 30, "hsk_levels": {1: 15, 2: 15}, "audio_mb": round(total_bytes / 1e6, 2),
            "duration_seconds": round(total_duration, 3), "checksums": "passed", "transcript_origin": "project_transcription"}

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", nargs="?", type=Path, default=ROOT / "data/processed/hsk3")
    args = parser.parse_args()
    print(json.dumps(validate(args.directory), indent=2))
