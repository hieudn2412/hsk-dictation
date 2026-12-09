#!/usr/bin/env python3
"""Shared normalization, pinyin and PCM inspection helpers."""
from __future__ import annotations
from array import array
import hashlib
import io
import json
from pathlib import Path
import re
import sys
import unicodedata
import wave

ROOT = Path(__file__).resolve().parents[1]
HANZI = re.compile(r"[\u3400-\u4dbf\u4e00-\u9fff]")
SYLLABLE = re.compile(r"[a-züv:]+[1-5]")


def write_json(path: Path, value: object) -> None:
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def normalize_answer(text: str) -> str:
    """Ignore punctuation/spacing; preserve Hanzi distinctions and number spellings."""
    return "".join(
        char for char in unicodedata.normalize("NFKC", text)
        if not char.isspace() and not unicodedata.category(char).startswith("P")
    )


def tone_marks(syllable: str) -> str:
    tone = int(syllable[-1])
    body = syllable[:-1].replace("u:", "ü").replace("v", "ü")
    if tone == 5:
        return body
    position = next((body.index(vowel) for vowel in ("a", "e") if vowel in body), None)
    if position is None:
        position = body.index("o") if "ou" in body else next(
            (index for index in range(len(body) - 1, -1, -1) if body[index] in "iouü"), None
        )
    if position is None:
        return syllable  # Preserve unusual source syllables rather than invent a reading.
    accents = {"a": "āáǎà", "e": "ēéěè", "i": "īíǐì", "o": "ōóǒò", "u": "ūúǔù", "ü": "ǖǘǚǜ"}
    return body[:position] + accents[body[position]][tone - 1] + body[position + 1:]


def length_band(length: int) -> str:
    return "short" if length <= 10 else "medium" if length <= 15 else "long"


def inspect_wav(path: Path, min_seconds: float, max_seconds: float) -> dict:
    payload = path.read_bytes()
    with wave.open(io.BytesIO(payload), "rb") as audio:
        channels, width, rate, frames, compression, _ = audio.getparams()
        if compression != "NONE" or width != 2 or channels != 1:
            raise ValueError("unsupported_audio_format")
        if rate < 16000 or rate > 96000:
            raise ValueError("unsupported_sample_rate")
        seconds = frames / rate
        if not min_seconds <= seconds <= max_seconds:
            raise ValueError("outside_duration_range")
        pcm = audio.readframes(frames)
        if len(pcm) != frames * width * channels:
            raise ValueError("truncated_audio")
    samples = array("h")
    samples.frombytes(pcm)
    if sys.byteorder != "little":
        samples.byteswap()
    peak = max((abs(sample) for sample in samples), default=0)
    if peak < 32:
        raise ValueError("near_silent_audio")
    clipped = sum(abs(sample) >= 32760 for sample in samples) / len(samples)
    if clipped > 0.01:
        raise ValueError("excessive_clipping")
    return {
        "duration_seconds": round(seconds, 4),
        "sample_rate_hz": rate,
        "channels": channels,
        "bit_depth": width * 8,
        "byte_size": len(payload),
        "sha256": hashlib.sha256(payload).hexdigest(),
        "peak_amplitude": round(peak / 32768, 6),
        "clipped_sample_ratio": round(clipped, 8),
    }

