#!/usr/bin/env python3
"""Verify all 30 HSK clips and the filtered, answer-safe API in a fresh session."""
import argparse
import hashlib
import http.cookiejar
import json
from pathlib import Path
import urllib.error
import urllib.parse
import urllib.request
ROOT = Path(__file__).resolve().parents[1]
def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", default="http://127.0.0.1:8080")
    args = parser.parse_args()
    rows = json.loads((ROOT / "data/processed/hsk3/lessons.json").read_text(encoding="utf-8"))["lessons"]
    jar = http.cookiejar.CookieJar()
    opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
    def csrf_headers():
        # Spring Security sets XSRF-TOKEN on every response; POSTs must echo it in X-XSRF-TOKEN.
        token = next((cookie.value for cookie in jar if cookie.name == "XSRF-TOKEN"), None)
        assert token, "Backend did not issue an XSRF-TOKEN cookie"
        return {"X-XSRF-TOKEN": urllib.parse.unquote(token)}
    def request(path, body=None, headers=None):
        data = None if body is None else json.dumps(body).encode("utf-8")
        extra = {**(csrf_headers() if data is not None else {}), **(headers or {})}
        return opener.open(urllib.request.Request(args.base_url + "/api" + path, data=data,
            headers={"Content-Type": "application/json", **extra}), timeout=15)
    def api(path, body=None):
        with request(path, body) as response: return json.load(response)
    def fails(path, status):
        try: request(path)
        except urllib.error.HTTPError as error: assert error.code == status, (path,error.code)
        else: raise AssertionError("Expected failure: " + path)
    def safe(value):
        serialized = json.dumps(value)
        for forbidden in ('"transcript"', '"correctAnswer"', '"pinyin"', '"expected"', '"answer_normalized"'):
            assert forbidden not in serialized, forbidden
    catalog = api("/catalog")
    assert catalog["source"] == "HSK 3.0" and catalog["hskVersion"] == "3.0"
    assert catalog["totalLessons"] == 30
    assert catalog["hskLevels"] == [{"level":1,"count":15},{"level":2,"count":15}]
    expected_bands = [{"hskLevel": level, "band": band,
                       "count": sum(1 for r in rows if r["hsk_level"] == level and r["length_band"] == band)}
                      for level in [1, 2] for band in ["short", "medium", "long"]]
    assert catalog["bandCounts"] == expected_bands, catalog["bandCounts"]
    assert api("/auth/me") == {"user": None, "googleEnabled": catalog_google_enabled(api)}
    assert api("/attempts")["totalElements"] == 0
    safe(api("/lessons"))
    for level in [1, 2]:
        for band in ["", "short", "medium", "long"]:
            selected = [r for r in rows if r["hsk_level"] == level and (not band or r["length_band"] == band)]
            query = "&hskLevel=" + str(level) + ("&band=" + band if band else "")
            found = []
            for page in range(max(1, (len(selected)+3)//4)):
                result = api("/lessons?size=4&page=" + str(page) + query)
                assert result["totalElements"] == len(selected)
                safe(result)
                found.extend(result["items"])
            assert [r["id"] for r in found] == sorted(r["id"] for r in selected)
    for invalid in ["hskLevel=","hskLevel=0","hskLevel=3","hskLevel=-1","hskLevel=text","band=invalid","page=-1","size=0","size=51"]:
        fails("/lessons?" + invalid, 400)
    # Regression IDs only; no old audio, answers or session data are retained.
    old_ids = ['BZNSYP000001', 'BZNSYP000002', 'BZNSYP000003', 'BZNSYP000004', 'BZNSYP000005', 'BZNSYP000006', 'BZNSYP000007', 'BZNSYP000008', 'BZNSYP000009', 'BZNSYP000010', 'BZNSYP000011', 'BZNSYP000012', 'BZNSYP000013', 'BZNSYP000014', 'BZNSYP000015', 'BZNSYP000016', 'BZNSYP000017', 'BZNSYP000018', 'BZNSYP000019', 'BZNSYP000020', 'BZNSYP000021', 'BZNSYP000022', 'BZNSYP000023', 'BZNSYP000024', 'BZNSYP000025', 'BZNSYP000026', 'BZNSYP000027', 'BZNSYP000028', 'BZNSYP000030', 'BZNSYP000031', 'BZNSYP000032', 'BZNSYP000033', 'BZNSYP000034', 'BZNSYP000035', 'BZNSYP000036', 'BZNSYP000038', 'BZNSYP000039', 'BZNSYP000040', 'BZNSYP000041', 'BZNSYP000043', 'BZNSYP000044', 'BZNSYP000045', 'BZNSYP000048', 'BZNSYP000049', 'BZNSYP000050', 'BZNSYP000051', 'BZNSYP000052', 'BZNSYP000053', 'BZNSYP000054', 'BZNSYP000055', 'BZNSYP000056', 'BZNSYP000058', 'BZNSYP000059', 'BZNSYP000060', 'BZNSYP000061', 'BZNSYP000062', 'BZNSYP000063', 'BZNSYP000064', 'BZNSYP000065', 'BZNSYP000066', 'BZNSYP000067', 'BZNSYP000068', 'BZNSYP000070', 'BZNSYP000071', 'BZNSYP000072', 'BZNSYP000073', 'BZNSYP000074', 'BZNSYP000075', 'BZNSYP000076', 'BZNSYP000077', 'BZNSYP000078', 'BZNSYP000079', 'BZNSYP000080', 'BZNSYP000081', 'BZNSYP000082', 'BZNSYP000083', 'BZNSYP000084', 'BZNSYP000086', 'BZNSYP000087', 'BZNSYP000088', 'BZNSYP000089', 'BZNSYP000090', 'BZNSYP000091', 'BZNSYP000092', 'BZNSYP000093', 'BZNSYP000094', 'BZNSYP000097', 'BZNSYP000098', 'BZNSYP000099', 'BZNSYP000100', 'BZNSYP000101', 'BZNSYP000102', 'BZNSYP000103', 'BZNSYP000104', 'BZNSYP000105', 'BZNSYP000106', 'BZNSYP000107', 'BZNSYP000108', 'BZNSYP000109', 'BZNSYP000110']
    for identifier in old_ids:
        for suffix in ["", "/audio", "/answer"]: fails("/lessons/" + identifier + suffix, 404)
    for row in rows:
        prefix = "/lessons/" + row["id"]
        detail = api(prefix); safe(detail)
        assert detail["hskLevel"] == row["hsk_level"] and detail["hskVersion"] == "3.0"
        with request(prefix + "/audio", headers={"Range":"bytes=0-43"}) as response:
            header = response.read()
            assert response.status == 206 and len(header) == 44
            assert header[:4] == b"RIFF" and header[8:12] == b"WAVE"
        with request(prefix + "/audio") as response:
            assert hashlib.sha256(response.read()).hexdigest() == row["audio"]["sha256"]
        answer = api(prefix + "/answer")
        assert answer["correctAnswer"] == row["transcript"] and answer["pinyin"] == row["pinyin"]
        correct = api(prefix + "/attempts", {"answer": row["answer_normalized"]})
        safe(correct)
        assert correct["grading"]["correct"] and correct["grading"]["score"] == 100
        incorrect = api(prefix + "/attempts", {"answer": row["answer_normalized"][1:]})
        safe(incorrect)
        assert not incorrect["grading"]["correct"] and incorrect["grading"]["editDistance"] == 1
        # The missing first character is a gap before the first typed one; the rest stays green.
        marks = incorrect["grading"]["characters"]
        assert marks[0]["gapBefore"] and all(m["type"] == "correct" for m in marks), marks
        assert not incorrect["grading"]["gapAtEnd"]
    history = api("/attempts?size=50")
    assert history["totalElements"] == 20 and len(history["items"]) == 20
    assert all(item["lessonId"].startswith("HSK3_") for item in history["items"])
    assert [item["id"] for item in api("/attempts?page=1&size=10")["items"]] == [item["id"] for item in history["items"][10:]]
    for invalid in ["page=-1", "size=0", "size=51"]:
        fails("/attempts?" + invalid, 400)
    with urllib.request.urlopen(args.base_url + "/api/attempts",timeout=15) as response:
        assert json.load(response)["totalElements"] == 0, "Session history leaked"
    try:
        urllib.request.urlopen(urllib.request.Request(args.base_url + "/api" + "/lessons/" + rows[0]["id"] + "/attempts",
            data=b'{"answer":"x"}', headers={"Content-Type": "application/json"}), timeout=15)
    except urllib.error.HTTPError as error: assert error.code == 403, error.code
    else: raise AssertionError("POST without CSRF token was accepted")
    report = {"dataset":"HSK 3.0","checked_lessons":30,"hsk_levels":{"1":15,"2":15},
        "audio_range_and_checksum":"passed","answers_and_pinyin":"passed","correct_and_incorrect_grades":"passed",
        "session_history":"passed","level_length_pagination":"passed","invalid_inputs":"passed",
        "answer_hiding":"passed","csrf_required":"passed","band_counts":"passed","aligned_feedback":"passed",
        "removed_bznsyp_ids_404":len(old_ids)}
    (ROOT / "artifacts").mkdir(exist_ok=True)
    (ROOT / "artifacts/hsk3-api-check.json").write_text(json.dumps(report,indent=2)+"\n",encoding="utf-8")
    print(json.dumps(report,indent=2))
def catalog_google_enabled(api):
    # Google sign-in depends on local credentials; the check accepts either state but requires a boolean.
    value = api("/auth/me")["googleEnabled"]
    assert isinstance(value, bool)
    return value
if __name__ == "__main__": main()
