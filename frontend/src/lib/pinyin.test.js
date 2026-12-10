import { expect, it } from "vitest";
import { pairPinyin } from "./pinyin.js";

it("pairs each Han character with one syllable and leaves punctuation bare", () => {
  expect(pairPinyin("很高兴。", "hěn gāo xìng")).toEqual([
    { character: "很", reading: "hěn" },
    { character: "高", reading: "gāo" },
    { character: "兴", reading: "xìng" },
    { character: "。", reading: null },
  ]);
});

it("refuses to pair when syllables and characters do not line up", () => {
  expect(pairPinyin("很高兴", "hěn gāoxìng")).toBeNull();
  expect(pairPinyin("很高", "hěn gāo xìng")).toBeNull();
  expect(pairPinyin("很高兴", "")).toBeNull();
  expect(pairPinyin("", "")).toBeNull();
});
