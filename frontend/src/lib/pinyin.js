const HAN = /\p{Script=Han}/u;

// Pairs each Han character with its pinyin syllable for <ruby> display.
// Returns null unless the syllables line up one-to-one with the Han characters,
// so callers fall back to the plain pinyin line instead of guessing.
export function pairPinyin(text, pinyin) {
  const syllables = (pinyin ?? "").trim().split(/\s+/).filter(Boolean);
  const characters = Array.from(text ?? "");
  const hanCount = characters.filter((character) => HAN.test(character)).length;
  if (!hanCount || hanCount !== syllables.length) return null;
  let next = 0;
  return characters.map((character) => ({
    character,
    reading: HAN.test(character) ? syllables[next++] : null,
  }));
}
