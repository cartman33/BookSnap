import type { OcrWord } from "../../api/types";

/**
 * 사진 위 문장 선택에 쓰는 순수 함수들입니다. (화면·제스처와 분리해 두어 단위 테스트가 쉽습니다.)
 *
 * 용어
 * - 단어 인덱스: 서버가 준 words 배열에서의 위치. 배열 순서가 곧 읽는 순서입니다.
 * - 범위(Range): [시작, 끝] 단어 인덱스. 양 끝을 모두 포함합니다.
 * - 선택(selected): 단어마다 골랐는지 여부를 담은 boolean 배열.
 */

/** 문장: 한 번 터치로 문장 전체를 고릅니다. 단어: 단어 하나씩 고릅니다. */
export type SelectionMode = "sentence" | "word";

export type Range = readonly [start: number, end: number];

/** 문장을 끝내는 부호 */
const TERMINATORS = ".!?…。！？";
/** 문장 끝 부호 뒤에 따라붙을 수 있는 닫는 따옴표·괄호 */
const CLOSERS = "\"'”’」』》〉)]}";

function isOneOf(char: string, set: string): boolean {
  return char !== "" && set.includes(char);
}

/** "끝났다." / "끝났다.”" 처럼 닫는 부호를 떼고 보면 문장 끝 부호로 끝나는가 */
function endsSentence(text: string): boolean {
  let end = text.length;
  while (end > 0 && isOneOf(text[end - 1], CLOSERS)) end--;
  return end > 0 && isOneOf(text[end - 1], TERMINATORS);
}

/** 닫는 부호와 문장 끝 부호로만 이루어진 조각인가 (OCR이 따옴표·마침표를 별도 단어로 떼어 주는 경우) */
function isTrailingPunctuation(text: string): boolean {
  if (text.length === 0) return false;
  for (const char of text) {
    if (!isOneOf(char, CLOSERS) && !isOneOf(char, TERMINATORS)) return false;
  }
  return true;
}

/**
 * 단어들을 문장으로 묶습니다. 반환값의 i번째 값은 i번째 단어가 속한 문장 번호입니다.
 *
 * - 마침표·물음표·느낌표 등으로 끝나는 단어에서 문장이 끝납니다.
 * - 문단이 바뀌면 부호가 없어도 문장을 끊습니다. (제목, 쪽 번호가 본문과 한 문장이 되지 않게)
 */
export function groupSentences(words: readonly OcrWord[]): number[] {
  const sentenceOf: number[] = new Array(words.length);
  let sentence = 0;
  // 문장 끝 부호를 이미 지났는가. 뒤따르는 닫는 따옴표(별도 단어로 올 수 있음)까지는 같은 문장에 넣습니다.
  let terminated = false;
  for (let i = 0; i < words.length; i++) {
    sentenceOf[i] = sentence;
    const { text, paragraph } = words[i];
    if (endsSentence(text)) {
      terminated = true;
    } else if (!isTrailingPunctuation(text)) {
      terminated = false;
    }

    const next = words[i + 1];
    if (!next) break;

    const paragraphEnds = next.paragraph !== paragraph;
    const sentenceEnds = terminated && !isTrailingPunctuation(next.text);
    if (paragraphEnds || sentenceEnds) {
      sentence++;
      terminated = false;
    }
  }
  return sentenceOf;
}

/** index번째 단어가 속한 문장의 범위 */
export function sentenceRange(sentenceOf: readonly number[], index: number): Range {
  let start = index;
  let end = index;
  while (start > 0 && sentenceOf[start - 1] === sentenceOf[index]) start--;
  while (end < sentenceOf.length - 1 && sentenceOf[end + 1] === sentenceOf[index]) end++;
  return [start, end];
}

/**
 * 두 단어 사이(읽는 순서)의 범위를 구합니다. 문장 모드에서는 양 끝을 문장 경계까지 넓힙니다.
 * a와 b의 순서는 상관없습니다. (아래에서 위로 끌어도 됩니다.)
 */
export function rangeBetween(sentenceOf: readonly number[], a: number, b: number, mode: SelectionMode): Range {
  const start = Math.min(a, b);
  const end = Math.max(a, b);
  if (mode === "word") return [start, end];
  return [sentenceRange(sentenceOf, start)[0], sentenceRange(sentenceOf, end)[1]];
}

/** 범위 안의 단어가 모두 선택되어 있는가 */
export function isRangeSelected(selected: readonly boolean[], [start, end]: Range): boolean {
  for (let i = start; i <= end; i++) {
    if (!selected[i]) return false;
  }
  return true;
}

/** 범위 안의 단어를 선택(value=true)하거나 해제(false)한 새 배열을 돌려줍니다. 원본은 바꾸지 않습니다. */
export function applyRange(selected: readonly boolean[], [start, end]: Range, value: boolean): boolean[] {
  const next = selected.slice();
  for (let i = start; i <= end; i++) next[i] = value;
  return next;
}

/**
 * 터치한 위치의 단어를 찾습니다.
 *
 * 책 한 쪽을 화면에 맞춰 줄이면 글자가 손가락보다 훨씬 작아집니다. 그래서 정확히 글자 위를 누르지 않아도,
 * 허용 거리(tolerance) 안에서 가장 가까운 단어를 돌려줍니다. 허용 거리 안에 단어가 없으면 null입니다.
 *
 * @param x,y 터치 위치 (사진 크기 대비 비율 0~1)
 * @param toleranceX,toleranceY 허용 거리 (같은 비율 단위)
 */
export function hitTest(
  words: readonly OcrWord[],
  x: number,
  y: number,
  toleranceX: number,
  toleranceY: number,
): number | null {
  let best: number | null = null;
  let bestScore = Infinity;
  for (let i = 0; i < words.length; i++) {
    const { box } = words[i];
    const dx = Math.max(box.x - x, 0, x - (box.x + box.width));
    const dy = Math.max(box.y - y, 0, y - (box.y + box.height));
    if (dx > toleranceX || dy > toleranceY) continue;

    // 글자 안쪽을 눌렀으면 0. 바깥이면 허용 거리 대비 얼마나 떨어졌는지로 비교합니다.
    const nx = toleranceX > 0 ? dx / toleranceX : 0;
    const ny = toleranceY > 0 ? dy / toleranceY : 0;
    const score = nx * nx + ny * ny;
    if (score < bestScore) {
      best = i;
      bestScore = score;
    }
  }
  return best;
}

/**
 * 선택한 단어들을 읽는 순서대로 이어 붙여 문장으로 만듭니다.
 *
 * - 바로 옆 단어끼리는 OCR이 알려 준 separator(붙임/띄어쓰기/문단 끝)를 그대로 씁니다.
 * - 사이를 건너뛰고 고른 조각들은 서로 다른 인용으로 보고 줄을 바꿉니다.
 */
export function composeText(words: readonly OcrWord[], selected: readonly boolean[]): string {
  let text = "";
  let previous = -1;
  for (let i = 0; i < words.length; i++) {
    if (!selected[i]) continue;
    if (previous >= 0) {
      text += previous === i - 1 ? words[previous].separator : "\n";
    }
    text += words[i].text;
    previous = i;
  }
  return text
    .split("\n")
    .map((line) => line.replace(/[ \t]+/g, " ").trim())
    .filter((line) => line.length > 0)
    .join("\n");
}

/** 선택된 단어 수 */
export function countSelected(selected: readonly boolean[]): number {
  let count = 0;
  for (const value of selected) if (value) count++;
  return count;
}

/**
 * 가로세로 비율을 유지하면서 사진을 영역 안에 꽉 차게(contain) 넣었을 때의 크기를 구합니다.
 */
export function fitContain(
  container: { width: number; height: number },
  image: { width: number; height: number },
): { width: number; height: number } {
  if (container.width <= 0 || container.height <= 0 || image.width <= 0 || image.height <= 0) {
    return { width: 0, height: 0 };
  }
  const scale = Math.min(container.width / image.width, container.height / image.height);
  return { width: image.width * scale, height: image.height * scale };
}
