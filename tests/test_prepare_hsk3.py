from array import array
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
import wave
from scripts import prepare_hsk3 as pipeline
from scripts.dataset_utils import inspect_wav, normalize_answer, tone_marks, length_band, write_json
from scripts.validate_dataset import validate
ROOT = Path(__file__).resolve().parents[1]

class HskTests(unittest.TestCase):
    def fixture(self, directory):
        manifest = json.loads((ROOT / "data/manifests/hsk3.json").read_text(encoding="utf-8"))
        rows = []
        (directory / "audio").mkdir()
        for segment in manifest["segments"]:
            segment["start_seconds"], segment["end_seconds"] = 1, 2
            segment["review"]["status"] = "approved"
            path = directory / "audio" / (segment["id"] + ".wav")
            with wave.open(str(path), "wb") as audio:
                audio.setnchannels(1); audio.setsampwidth(2); audio.setframerate(24000)
                audio.writeframes(array("h", [1000,-1000]*12000).tobytes())
            segment["review"]["verified_pcm_sha256"] = hashlib.sha256(array("h", [1000,-1000]*12000).tobytes()).hexdigest()
            answer = normalize_answer(segment["transcript"])
            rows.append({**segment, "audio_url":"audio/"+path.name,"audio":inspect_wav(path,1,1),
                "source_audio_sha256":manifest["source_files"]["hsk"+str(segment["hsk_level"])+".mp3"]["sha256"],
                "answer_normalized":answer,"character_count":len(answer),"length_band":length_band(len(answer)),
                "pinyin":" ".join(tone_marks(s) for s in segment["pinyin_numbered"].split())})
        write_json(directory/"manifest.json",manifest)
        document = {"lesson_count":30,"lessons":rows,"hsk_version":"3.0",
                    "source":{"dataset":"HSK 3.0"},"transcript_origin":"project_transcription"}
        write_json(directory/"lessons.json",document)
        (directory/"lessons.jsonl").write_text("".join(json.dumps(r)+"\n" for r in rows),encoding="utf-8")
        write_json(directory/"report.json",{"exported_lessons":30,"audio_bytes":sum(r["audio"]["byte_size"] for r in rows),"total_duration_seconds":30})
        return document

    def test_roundtrip_and_audio_tampering(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory=Path(temporary)
            document=self.fixture(directory)
            self.assertEqual(validate(directory,directory/"manifest.json")["validated_lessons"],30)
            path=directory/document["lessons"][0]["audio_url"]
            payload=path.read_bytes()
            path.write_bytes(payload[:-2]+b"\0\0")
            with self.assertRaisesRegex(ValueError,"checksum mismatch"):
                validate(directory,directory/"manifest.json")

    def test_rejects_level_provenance_and_pinyin_changes(self):
        for field,value in [("hsk_level",2),("pinyin_numbered","ni3"),("source_audio_sha256","0"*64)]:
            with self.subTest(field=field),tempfile.TemporaryDirectory() as temporary:
                directory=Path(temporary);document=self.fixture(directory)
                document["lessons"][0][field]=value
                write_json(directory/"lessons.json",document)
                with self.assertRaises(ValueError):validate(directory,directory/"manifest.json")

    def test_builder_rejects_wrong_counts_and_source_hash(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory=Path(temporary)
            with self.assertRaisesRegex(ValueError,"15 reviewed"):
                pipeline.prepare({"segments":[]},directory,directory/"output")
            manifest=json.loads((ROOT/"data/manifests/hsk3.json").read_text(encoding="utf-8"))
            for name in manifest["source_files"]:(directory/name).write_bytes(b"tampered")
            with self.assertRaisesRegex(ValueError,"Source checksum mismatch"):
                pipeline.prepare(manifest,directory,directory/"output")
if __name__=="__main__":unittest.main()
