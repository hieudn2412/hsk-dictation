from array import array
from pathlib import Path
import tempfile
import unittest
import wave

from scripts import dataset_utils as pipeline


class NormalizationTests(unittest.TestCase):
    def test_answer_normalization_does_not_merge_distinct_hanzi(self):
        self.assertEqual(pipeline.normalize_answer(" 你好，世界！\n"), "你好世界")
        self.assertNotEqual(pipeline.normalize_answer("他"), pipeline.normalize_answer("她"))
        self.assertNotEqual(pipeline.normalize_answer("二十"), pipeline.normalize_answer("20"))

    def test_vowel_placement_and_neutral_tones(self):
        for source, expected in [("liu2", "liú"), ("gui3", "guǐ"), ("shui3", "shuǐ"),
                                 ("ou1", "ōu"), ("lü4", "lǜ"), ("ma5", "ma")]:
            self.assertEqual(pipeline.tone_marks(source), expected)


class AudioTests(unittest.TestCase):
    def make_wav(self, path, value=1000):
        with wave.open(str(path), "wb") as audio:
            audio.setnchannels(1)
            audio.setsampwidth(2)
            audio.setframerate(16000)
            audio.writeframes(array("h", [value, -value] * 8000).tobytes())

    def test_valid_pcm_and_exact_duration_boundaries(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "audio.wav"
            self.make_wav(path)
            result = pipeline.inspect_wav(path, 1, 1)
            self.assertEqual(result["duration_seconds"], 1)
            self.assertEqual(result["byte_size"], path.stat().st_size)
            self.assertEqual(len(result["sha256"]), 64)
            with self.assertRaisesRegex(ValueError, "outside_duration_range"):
                pipeline.inspect_wav(path, 2, 12)

    def test_truncated_audio_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "audio.wav"
            self.make_wav(path)
            path.write_bytes(path.read_bytes()[:-200])
            with self.assertRaisesRegex(ValueError, "truncated_audio"):
                pipeline.inspect_wav(path, 1, 12)

    def test_silence_and_excessive_clipping_are_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "audio.wav"
            for value, reason in [(0, "near_silent_audio"), (32767, "excessive_clipping")]:
                self.make_wav(path, value)
                with self.assertRaisesRegex(ValueError, reason):
                    pipeline.inspect_wav(path, 1, 12)
