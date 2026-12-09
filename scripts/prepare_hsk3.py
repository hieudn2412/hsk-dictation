#!/usr/bin/env python3
"""Fetch official HSK 3.0 sources and reproduce the reviewed sentence clips."""
from __future__ import annotations
import argparse
from collections import Counter
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import urllib.request
import wave
import zipfile

try:
    from .dataset_utils import ROOT, normalize_answer, inspect_wav, length_band, tone_marks, write_json
except ImportError:
    from dataset_utils import ROOT, normalize_answer, inspect_wav, length_band, tone_marks, write_json

SOURCE_URL = "https://hsk-sample-1409982902.cos.ap-beijing.myqcloud.com/HSK3.0.zip"
MANIFEST = ROOT / "data/manifests/hsk3.json"
RAW = ROOT / "data/raw/hsk3"
OUTPUT = ROOT / "data/processed/hsk3"


class RemoteZip(io.RawIOBase):
    """Read only requested ZIP members; never fetch the full 395 MB archive."""
    def __init__(self, url: str):
        self.url = url
        with urllib.request.urlopen(urllib.request.Request(url, method="HEAD"), timeout=45) as response:
            self.size = int(response.headers["Content-Length"])
            self.etag = response.headers.get("ETag", "")
        self.position = 0

    def seekable(self): return True
    def readable(self): return True
    def tell(self): return self.position
    def seek(self, offset, whence=0):
        self.position = offset if whence == 0 else self.position + offset if whence == 1 else self.size + offset
        if self.position < 0: raise ValueError("Invalid ZIP offset")
        return self.position

    def read(self, size=-1):
        size = self.size - self.position if size < 0 else min(size, self.size - self.position)
        if not size: return b""
        if size > 40_000_000: raise ValueError("Unexpected large ZIP read")
        start = self.position
        headers = {"Range": f"bytes={start}-{start + size - 1}"}
        if self.etag: headers["If-Match"] = self.etag
        with urllib.request.urlopen(urllib.request.Request(self.url, headers=headers), timeout=90) as response:
            if response.status != 206: raise ValueError("Source server must support HTTP Range")
            if not response.headers.get("Content-Range", "").startswith(f"bytes {start}-"):
                raise ValueError("Wrong HTTP range returned")
            payload = response.read(size + 1)
        if len(payload) != size: raise ValueError("Truncated ZIP response")
        self.position += size
        return payload


def source_files():
    for level, chinese in ((1, "一"), (2, "二")):
        for suffix, extension in (("", "pdf"), ("答案", "pdf"), ("", "mp3")):
            member = f"HSK/{'音频/' if extension == 'mp3' else ''}HSK（{chinese}级）样卷{suffix}.{extension}"
            yield level, member, f"hsk{level}{'-answers' if suffix else ''}.{extension}"


def download_sources(raw: Path):
    raw.mkdir(parents=True, exist_ok=True)
    files = {}
    with zipfile.ZipFile(RemoteZip(SOURCE_URL)) as archive:
        for level, member, filename in source_files():
            path = raw / filename
            info = archive.getinfo(member)
            if not path.exists():
                payload = archive.read(member)
                path.write_bytes(payload)
            payload = path.read_bytes()
            import zlib
            if len(payload) != info.file_size or zlib.crc32(payload) != info.CRC:
                raise ValueError(f"Corrupt source: {filename}")
            files[filename] = {"member": member, "sha256": hashlib.sha256(payload).hexdigest(), "bytes": len(payload)}
            print(f"Source verified: {filename} ({len(payload)} bytes)", flush=True)
    write_json(raw / "sources.json", {"url": SOURCE_URL, "files": files})


def prepare(manifest: dict, raw: Path, output: Path):
    segments = manifest["segments"]
    if len(segments) != 30 or Counter(s["hsk_level"] for s in segments) != {1: 15, 2: 15}:
        raise ValueError("Expected 15 reviewed sentences per HSK level")
    if manifest.get("hsk_version") != "3.0" or manifest.get("transcript_origin") != "project_transcription":
        raise ValueError("Invalid HSK version or transcription origin")
    identifiers = set()
    for segment in segments:
        level = segment["hsk_level"]
        exam = {1: "H124169Z", 2: "H225172Z"}[level]
        identifier = segment["id"]
        if (segment.get("hsk_version") != "3.0" or segment["exam_code"] != exam
                or identifier != f"HSK3_L{level}_{exam}_Q{segment['question']:02}_T{segment['turn']:02}"
                or not re.fullmatch(r"HSK3_L[12]_[A-Z0-9]+_Q\d{2}_T\d{2}", identifier)
                or identifier in identifiers):
            raise ValueError("Invalid or duplicate HSK source identity")
        identifiers.add(identifier)
    output.mkdir(parents=True, exist_ok=True)
    (output / "audio").mkdir(exist_ok=True)
    source_hashes = {}
    for filename, expected in manifest["source_files"].items():
        actual = hashlib.sha256((raw / filename).read_bytes()).hexdigest()
        if actual != expected["sha256"]: raise ValueError(f"Source checksum mismatch: {filename}")
        source_hashes[filename] = actual
    rows, seen = [], set()
    for segment in segments:
        answer = normalize_answer(segment["transcript"])
        if not 2 <= len(answer) <= 20 or answer in seen: raise ValueError("Invalid or duplicate sentence")
        if segment["review"]["status"] != "approved": raise ValueError("Unreviewed segment")
        if len(segment["pinyin_numbered"].split()) != len(answer): raise ValueError("Pinyin alignment mismatch")
        seen.add(answer)
        start, end = segment["start_seconds"], segment["end_seconds"]
        if not 0 < end - start <= 12: raise ValueError("Invalid segment timestamps")
        filename = f"hsk{segment['hsk_level']}.mp3"
        path = output / "audio" / f"{segment['id']}.wav"
        subprocess.run(["ffmpeg", "-nostdin", "-hide_banner", "-loglevel", "error", "-y", "-i", str(raw / filename),
                        "-ss", str(start), "-t", str(round(end-start, 4)), "-ac", "1", "-ar", "24000", "-c:a", "pcm_s16le", str(path)], check=True)
        with wave.open(str(path), "rb") as clip:
            pcm_hash = hashlib.sha256(clip.readframes(clip.getnframes())).hexdigest()
        if pcm_hash != segment["review"].get("verified_pcm_sha256"):
            raise ValueError(f"Clip differs from the verified audio: {segment['id']}")
        rows.append({**segment, "hsk_version": "3.0", "answer_normalized": answer,
                     "pinyin": " ".join(tone_marks(s) for s in segment["pinyin_numbered"].split()),
                     "character_count": len(answer), "length_band": length_band(len(answer)),
                     "audio_url": f"audio/{path.name}", "audio": inspect_wav(path, 0.5, 12),
                     "source_audio_sha256": source_hashes[filename], "speaker_id": segment["speaker"],
                     "transcript_origin": "project_transcription", "source_url": SOURCE_URL})
    source = {"dataset": "HSK 3.0", "url": "https://www.chinesetest.cn/", "audio_url": SOURCE_URL,
              "attribution": "CTI / Center for Language Education and Cooperation",
              "rights": "Official exam sample audio; original copyright retained. Project-authored transcription."}
    document = {"schema_version": 2, "dataset": "HSK 3.0 — 30 short sentences", "hsk_version": "3.0",
                "source": source, "transcript_origin": "project_transcription", "review_status": "approved",
                "lesson_count": len(rows), "lessons": rows}
    write_json(output / "lessons.json", document)
    (output / "lessons.jsonl").write_text("".join(json.dumps(row, ensure_ascii=False) + "\n" for row in rows), encoding="utf-8")
    report = {"exported_lessons": len(rows), "hsk_levels": dict(Counter(row["hsk_level"] for row in rows)),
              "total_duration_seconds": round(sum(row["audio"]["duration_seconds"] for row in rows), 3),
              "audio_bytes": sum(row["audio"]["byte_size"] for row in rows), "transcript_origin": "project_transcription"}
    write_json(output / "report.json", report)
    print(json.dumps(report, indent=2))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--download-only", action="store_true")
    parser.add_argument("--offline", action="store_true")
    parser.add_argument("--manifest", type=Path, default=MANIFEST)
    parser.add_argument("--raw", type=Path, default=RAW)
    parser.add_argument("--output", type=Path, default=OUTPUT)
    args = parser.parse_args()
    if not args.offline: download_sources(args.raw)
    if not args.download_only: prepare(json.loads(args.manifest.read_text(encoding="utf-8")), args.raw, args.output)


if __name__ == "__main__": main()
