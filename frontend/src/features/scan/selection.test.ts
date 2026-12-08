import type { OcrWord } from "../../api/types";
import {
  applyRange,
  composeText,
  countSelected,
  fitContain,
  groupSentences,
  hitTest,
  isRangeSelected,
  rangeBetween,
  sentenceRange,
} from "./selection";

/**
 * 테스트용 단어를 만듭니다. 한 줄에 여러 단어를 가로로 늘어놓습니다.
 * [text, separator, paragraph] 형태로 적습니다.
 */
function layout(lines: [string, string, number][][]): OcrWord[] {
  const words: OcrWord[] = [];
  lines.forEach((line, lineIndex) => {
    let x = 0.1;
    for (const [text, separator, paragraph] of line) {
      const width = 0.03 * text.length;
      words.push({ text, separator, paragraph, box: { x, y: 0.1 + lineIndex * 0.05, width, height: 0.03 } });
      x += width + 0.01;
    }
  });
  return words;
}

// 0:오늘도 1:읽었다 2:. 3:좋은 4:문장은 5:남는다. | 6:“정말?” 7:그가 8:물었다. | 9:42
const WORDS = layout([
  [
    ["오늘도", " ", 0],
    ["읽었다", "", 0],
    [".", " ", 0],
  ],
  [
    ["좋은", " ", 0],
    ["문장은", " ", 0],
    ["남는다.", "\n", 0],
  ],
  [
    ["“정말?”", " ", 1],
    ["그가", " ", 1],
    ["물었다.", "\n", 1],
  ],
  [["42", "\n", 2]],
]);

const none = () => WORDS.map(() => false);

describe("groupSentences", () => {
  it("마침표·물음표로 끝나는 단어에서 문장을 끊는다", () => {
    expect(groupSentences(WORDS)).toEqual([0, 0, 0, 1, 1, 1, 2, 3, 3, 4]);
  });

  it("문단이 바뀌면 부호가 없어도 문장을 끊는다", () => {
    const words = layout([[["제목", "\n", 0]], [["본문", " ", 1], ["시작", "\n", 1]]]);
    expect(groupSentences(words)).toEqual([0, 1, 1]);
  });

  it("마침표 뒤에 따로 떨어져 나온 닫는 따옴표는 앞 문장에 붙인다", () => {
    const words = layout([[["“끝났다.", "", 0], ["”", " ", 0], ["그는", " ", 0], ["웃었다.", "\n", 0]]]);
    expect(groupSentences(words)).toEqual([0, 0, 1, 1]);
  });

  it("소수점이나 단어 중간의 점에서는 끊지 않는다", () => {
    const words = layout([[["원주율은", " ", 0], ["3.14", " ", 0], ["이다.", "\n", 0]]]);
    expect(groupSentences(words)).toEqual([0, 0, 0]);
  });

  it("단어가 없으면 빈 배열을 돌려준다", () => {
    expect(groupSentences([])).toEqual([]);
  });
});

describe("sentenceRange / rangeBetween", () => {
  const sentenceOf = groupSentences(WORDS);

  it("단어가 속한 문장의 처음과 끝을 찾는다", () => {
    expect(sentenceRange(sentenceOf, 1)).toEqual([0, 2]);
    expect(sentenceRange(sentenceOf, 4)).toEqual([3, 5]);
    expect(sentenceRange(sentenceOf, 6)).toEqual([6, 6]);
    expect(sentenceRange(sentenceOf, 9)).toEqual([9, 9]);
  });

  it("단어 모드에서는 끌기 시작한 단어부터 끝난 단어까지만 고른다", () => {
    expect(rangeBetween(sentenceOf, 1, 4, "word")).toEqual([1, 4]);
    expect(rangeBetween(sentenceOf, 4, 1, "word")).toEqual([1, 4]);
  });

  it("문장 모드에서는 양 끝을 문장 경계까지 넓힌다", () => {
    expect(rangeBetween(sentenceOf, 1, 4, "sentence")).toEqual([0, 5]);
    expect(rangeBetween(sentenceOf, 8, 4, "sentence")).toEqual([3, 8]);
    expect(rangeBetween(sentenceOf, 4, 4, "sentence")).toEqual([3, 5]);
  });
});

describe("applyRange / isRangeSelected", () => {
  it("범위를 선택하거나 해제하고, 원본 배열은 바꾸지 않는다", () => {
    const before = none();
    const selected = applyRange(before, [3, 5], true);

    expect(before.every((value) => !value)).toBe(true);
    expect(countSelected(selected)).toBe(3);
    expect(isRangeSelected(selected, [3, 5])).toBe(true);
    expect(isRangeSelected(selected, [2, 5])).toBe(false);

    const erased = applyRange(selected, [4, 4], false);
    expect(isRangeSelected(erased, [3, 5])).toBe(false);
    expect(countSelected(erased)).toBe(2);
  });
});

describe("hitTest", () => {
  const TOLERANCE = 0.02;

  it("글자 안쪽을 누르면 그 단어를 찾는다", () => {
    const box = WORDS[4].box;
    expect(hitTest(WORDS, box.x + box.width / 2, box.y + box.height / 2, TOLERANCE, TOLERANCE)).toBe(4);
  });

  it("조금 빗나가도 허용 거리 안에서 가장 가까운 단어를 찾는다", () => {
    const box = WORDS[4].box;
    // 글자 바로 아래(줄 사이)를 누른 경우: 위 줄의 단어가 더 가깝다
    expect(hitTest(WORDS, box.x + box.width / 2, box.y + box.height + 0.005, TOLERANCE, TOLERANCE)).toBe(4);
    // 두 단어 사이의 틈: 더 가까운 쪽
    const gapNearLeft = WORDS[3].box.x + WORDS[3].box.width + 0.002;
    expect(hitTest(WORDS, gapNearLeft, box.y + 0.01, TOLERANCE, TOLERANCE)).toBe(3);
  });

  it("허용 거리 밖이면 null을 돌려준다", () => {
    expect(hitTest(WORDS, 0.9, 0.9, TOLERANCE, TOLERANCE)).toBeNull();
    expect(hitTest([], 0.5, 0.5, TOLERANCE, TOLERANCE)).toBeNull();
  });

  it("허용 거리가 0이면 정확히 글자 위를 눌러야 한다", () => {
    const box = WORDS[0].box;
    expect(hitTest(WORDS, box.x + 0.001, box.y + 0.001, 0, 0)).toBe(0);
    expect(hitTest(WORDS, box.x - 0.001, box.y + 0.001, 0, 0)).toBeNull();
  });
});

describe("composeText", () => {
  it("이웃한 단어는 OCR이 알려 준 구분자로 잇는다", () => {
    const selected = applyRange(none(), [0, 5], true);
    // "읽었다" 뒤의 마침표는 붙이고, 줄이 바뀐 곳은 띄어 쓴다
    expect(composeText(WORDS, selected)).toBe("오늘도 읽었다. 좋은 문장은 남는다.");
  });

  it("문단이 바뀌는 곳은 줄을 바꾼다", () => {
    const selected = applyRange(none(), [3, 8], true);
    expect(composeText(WORDS, selected)).toBe("좋은 문장은 남는다.\n“정말?” 그가 물었다.");
  });

  it("건너뛰고 고른 조각들은 줄을 바꿔 나눈다", () => {
    let selected = applyRange(none(), [0, 2], true);
    selected = applyRange(selected, [7, 8], true);
    expect(composeText(WORDS, selected)).toBe("오늘도 읽었다.\n그가 물었다.");
  });

  it("아무것도 고르지 않으면 빈 문자열이다", () => {
    expect(composeText(WORDS, none())).toBe("");
  });

  it("선택의 마지막 단어 뒤 구분자는 붙이지 않는다", () => {
    expect(composeText(WORDS, applyRange(none(), [0, 0], true))).toBe("오늘도");
  });
});

describe("fitContain", () => {
  it("비율을 유지하면서 영역 안에 꽉 차게 맞춘다", () => {
    // 세로로 긴 사진을 가로로 넓은 영역에: 높이에 맞춘다
    expect(fitContain({ width: 400, height: 300 }, { width: 600, height: 900 })).toEqual({ width: 200, height: 300 });
    // 가로로 긴 사진: 너비에 맞춘다
    expect(fitContain({ width: 400, height: 600 }, { width: 800, height: 400 })).toEqual({ width: 400, height: 200 });
  });

  it("크기를 아직 모르면 0을 돌려준다", () => {
    expect(fitContain({ width: 0, height: 0 }, { width: 600, height: 900 })).toEqual({ width: 0, height: 0 });
  });
});
