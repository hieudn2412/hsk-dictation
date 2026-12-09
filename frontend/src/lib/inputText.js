export function normalizeInput(value) {
  return value.normalize("NFKC").replace(/[\p{P}\p{Z}\s]/gu, "");
}
