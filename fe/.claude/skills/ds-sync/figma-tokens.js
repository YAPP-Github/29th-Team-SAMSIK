// Figma use_figma로 실행하는 읽기 전용 스크립트. tokens.css 전체 내용(css)과 검사값(sum)을 돌려준다.
// 모르는 모양이 나오면 추측하지 않고 멈춘다. 멈추면 무엇을 토큰으로 만들지 정한 뒤 여기를 고친다.
const round = (n) => Math.round(n * 10000) / 10000;
const rem = (px) => (round(px) === 0 ? "0" : `${round(px / 16)}rem`);
const hex = (n) =>
  Math.round(n * 255)
    .toString(16)
    .padStart(2, "0");
const slug = (name) => name.toLowerCase().replace(/[\s/]+/g, "-");
const sortKey = (name) => name.replace(/\d+/g, (d) => d.padStart(5, "0"));
const byName = ([a], [b]) => (sortKey(a) < sortKey(b) ? -1 : 1);

for (const c of await figma.variables.getLocalVariableCollectionsAsync()) {
  if (c.modes.length > 1) throw new Error(`모드가 여러 개인 컬렉션: ${c.name}`);
}

const colors = [];
const radii = [];
const spacing = [];
for (const v of await figma.variables.getLocalVariablesAsync()) {
  const value = Object.values(v.valuesByMode)[0];
  if (value.type === "VARIABLE_ALIAS") throw new Error(`다른 변수를 가리키는 변수: ${v.name}`);
  if (v.name.startsWith("Color/")) {
    const { r, g, b, a = 1 } = value;
    colors.push([slug(v.name), `#${hex(r)}${hex(g)}${hex(b)}${a < 1 ? hex(a) : ""}`]);
  } else if (v.name.startsWith("Radius-")) radii.push([slug(v.name), `${round(value)}px`]);
  else if (v.name.startsWith("Spacing/")) spacing.push(round(value));
  // 글자 값은 아래 텍스트 스타일에서 읽는다
  else if (!v.name.startsWith("Typography/")) throw new Error(`모르는 변수: ${v.name}`);
}

const texts = new Map();
const families = new Set();
for (const s of await figma.getLocalTextStylesAsync()) {
  if (s.lineHeight.unit !== "PIXELS" || s.letterSpacing.unit !== "PIXELS")
    throw new Error(`px이 아닌 텍스트 스타일: ${s.name}`);
  const [group, weight] = s.name.split("/");
  const value = [s.fontSize, s.lineHeight.value, s.letterSpacing.value].map(round);
  const text = texts.get(group) ?? { value, weights: [] };
  if (String(text.value) !== String(value)) throw new Error(`두께마다 크기가 다름: ${group}`);
  text.weights.push(weight);
  texts.set(group, text);
  families.add(s.fontName.family);
}

const vars = (list) => list.sort(byName).map(([name, value]) => `  --${name}: ${value};`);
const css = `/*
 * Figma DS CORE에서 만든 파일. 직접 고치지 않는다. ds-sync 스킬로 다시 만든다.
 *
 * 아래 값은 토큰으로 만들지 않고, Figma에서 바뀌면 diff에 보이도록 적어 둔다.
 * 글꼴: ${[...families].sort().join(", ")}
 * 간격(px): ${spacing.sort((a, b) => a - b).join(", ")}
 */
@theme {
  --color-*: initial;
${vars(colors).join("\n")}

  --radius-*: initial;
${vars(radii).join("\n")}

  --text-*: initial;
${[...texts]
  .sort(byName)
  .map(([group, { value, weights }]) => {
    const name = `--text-${slug(group)}`;
    const [size, line, letter] = value;
    return `
  /* ${group}: ${size}px / ${line}px / ${letter}px · ${weights.join(", ")} */
  ${name}: ${rem(size)};
  ${name}--line-height: ${rem(line)};
  ${name}--letter-spacing: ${rem(letter)};`;
  })
  .join("\n")}
}
`;

let sum = 0;
for (const ch of css) sum = (sum * 31 + ch.codePointAt(0)) >>> 0;
return { sum, css };
