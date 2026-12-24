import assert from "node:assert/strict";
import { readdirSync, readFileSync } from "node:fs";
import { test } from "node:test";
import { isPolish, texts } from "./i18n";

test("both languages have the same texts and none is empty", () => {
  assert.deepEqual(Object.keys(texts.pl).sort(), Object.keys(texts.en).sort());
  for (const language of [texts.pl, texts.en]) {
    for (const [key, text] of Object.entries(language)) assert.notEqual(text.trim(), "", key);
  }
});

test("Polish on a Polish phone, English on every other, and the choice wins", () => {
  assert.equal(isPolish("system", "pl-PL"), true);
  assert.equal(isPolish("system", "pl"), true);
  assert.equal(isPolish("system", "de-DE"), false);
  assert.equal(isPolish("system", "en-US"), false);
  assert.equal(isPolish("en", "pl-PL"), false);
  assert.equal(isPolish("pl", "en-US"), true);
});

test("captions fit in a tile of the smallest phone", () => {
  const captions = [
    ...(["tempSub", "noCharge", "noCurrent", "noRuntime", "remaining"] as const),
    ...(["todayDown", "todayUp", "rebootNow", "rebootSoon"] as const),
  ];
  for (const key of captions) assert.ok(texts.pl[key].length <= 12, key);
});

/** Words written straight into a component would be seen in one language only. */
test("screens take their words from the dictionary", () => {
  // Names, and the three keys the script in the title bar "prints".
  const names = [
    ...["device_info.sh", "$ ./device_info.sh", "os", "dev", "soc"],
    ...["NullPointer Studio", "Polski", "English"],
  ];
  const files = [
    ...["src/routes/index.tsx", "src/routes/__root.tsx", "src/components/studio-badge.tsx"],
    ...readdirSync("src/components/hud").map((file) => `src/components/hud/${file}`),
  ];
  const found = files.flatMap((file) => {
    const code = readFileSync(file, "utf8")
      .replace(/\/\*[\s\S]*?\*\//g, "")
      .replace(/^\s*\/\/.*$/gm, "");
    const between = code.matchAll(/>([^<>{}=;()]*[a-ząćęłńóśźż]{2}[^<>{}=;()]*)<\//gi);
    const props = code.matchAll(
      /\b(?:label|sub|title|alt|placeholder)="([^"]*[a-ząćęłńóśźż]{2}[^"]*)"/gi,
    );
    return [...between, ...props]
      .map((match) => match[1].trim())
      .filter((text) => !names.includes(text))
      .map((text) => `${file}: ${text}`);
  });
  assert.deepEqual(found, []);
});
