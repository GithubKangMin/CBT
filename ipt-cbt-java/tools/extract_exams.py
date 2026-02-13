#!/usr/bin/env python3
"""Extract 2024 1/2/3 rounds of 정보처리기사 필기 questions from PDFs into JSON."""

from __future__ import annotations

import json
import re
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, List

from pypdf import PdfReader

MARKER_TO_NUM = {"①": 1, "②": 2, "③": 3, "④": 4}
HEADER_KEYWORDS = [
    "정보처리기사",
    "최신 기출문제",
    "시험 회차",
    "수험번호",
    "성      명",
    "필기",
]
NOISE_CUTOFF_PATTERNS = [
    r"필기\s*기출문제",
    r"최신\s*기출문제",
    r"정답\s*&\s*해설",
    r"정답\s*및\s*해설",
]


@dataclass
class ExamMeta:
    exam_id: str
    title: str
    year: int
    round_no: int
    file_name: str


EXAMS = [
    ExamMeta(
        exam_id="2024-1",
        title="2024년 1회 필기",
        year=2024,
        round_no=1,
        file_name="[이기적] 정보처리기사 필기(2024년 1회 기출문제).pdf",
    ),
    ExamMeta(
        exam_id="2024-2",
        title="2024년 2회 필기",
        year=2024,
        round_no=2,
        file_name="[이기적] 정보처리기사 필기(2024년 2회 기출문제).pdf",
    ),
    ExamMeta(
        exam_id="2024-3",
        title="2024년 3회 필기",
        year=2024,
        round_no=3,
        file_name="[이기적] 정보처리기사 필기(2024년 3회 기출문제).pdf",
    ),
]


def normalize_lines(lines: List[str]) -> List[str]:
    """Fix split numeric lines like '7' + '0 ...' => '70 ...'."""
    out: List[str] = []
    i = 0
    while i < len(lines):
        s = lines[i].strip()
        if re.fullmatch(r"\d{1,2}", s) and i + 1 < len(lines):
            nxt = lines[i + 1].strip()
            if re.match(r"^\d\s+\S", nxt):
                out.append(s + nxt)
                i += 2
                continue
        out.append(lines[i])
        i += 1
    return out


def compact_ws(text: str) -> str:
    text = text.replace("\u0007", " ").replace("\u0000", " ")
    text = text.replace("\t", " ")
    text = " ".join(text.split())
    return text.strip()


def strip_trailing_noise(value: str) -> str:
    text = value
    for pattern in NOISE_CUTOFF_PATTERNS:
        m = re.search(pattern, text)
        if m:
            text = text[: m.start()]
    # If answer key fragments leak in, trim from first dense pair sequence.
    m = re.search(r"(?:\b\d{1,3}\s*[①②③④]\b\s*){2,}", text)
    if m:
        text = text[: m.start()]
    # Some pages append long number lists (from answer tables) to options.
    m = re.search(r"\s(\d{2,3}(?:\s+\d{1,3}){3,})\s*$", text)
    if m:
        text = text[: m.start()].strip()
    return compact_ws(text)


def line_to_question_start(line: str, expected: int) -> str | None:
    m = re.match(r"^\s*(\d{1,3})\s+(.+\S.*)$", line)
    if m and int(m.group(1)) == expected:
        return m.group(2).strip()

    # Some pages prepend header then put question number in the same line.
    m = re.search(rf"(?<!\d)0?{expected}\s+(.+\S.*)$", line)
    if m:
        prefix = line[: m.start()]
        if any(key in prefix for key in HEADER_KEYWORDS):
            return m.group(1).strip()
    return None


def parse_question_block(lines: List[str]) -> Dict[str, object]:
    stem_parts: List[str] = []
    options = {1: "", 2: "", 3: "", 4: ""}
    current_option = 0

    for raw in lines:
        line = compact_ws(raw)
        if not line:
            continue

        parts = re.split(r"([①②③④])", line)
        if len(parts) == 1:
            if current_option == 0:
                if any(key in line for key in HEADER_KEYWORDS):
                    continue
                stem_parts.append(line)
            else:
                options[current_option] = compact_ws(options[current_option] + " " + line)
            continue

        prefix = parts[0].strip()
        if prefix:
            if current_option == 0:
                stem_parts.append(prefix)
            else:
                options[current_option] = compact_ws(options[current_option] + " " + prefix)

        i = 1
        while i + 1 < len(parts):
            marker = parts[i]
            content = parts[i + 1].strip()
            current_option = MARKER_TO_NUM[marker]
            if content:
                if options[current_option]:
                    options[current_option] = compact_ws(options[current_option] + " " + content)
                else:
                    options[current_option] = compact_ws(content)
            i += 2

    stem = compact_ws(" ".join(stem_parts))
    option_list = [strip_trailing_noise(options[i]) for i in range(1, 5)]
    return {"text": stem, "options": option_list}


def extract_questions(lines: List[str]) -> Dict[int, Dict[str, object]]:
    questions: Dict[int, Dict[str, object]] = {}

    expected = 1
    current_block: List[str] = []
    in_questions = False

    for line in lines:
        if expected <= 100:
            start = line_to_question_start(line, expected)
            if start is not None:
                if in_questions and current_block:
                    questions[expected - 1] = parse_question_block(current_block)
                current_block = [start]
                in_questions = True
                expected += 1
            elif in_questions:
                current_block.append(line)
        else:
            # Keep collecting Q100 until answer section begins.
            s = line.strip()
            if re.match(r"^\s*0?1\s*[①②③④](?:\s|$)", s):
                break
            if any(k in s for k in ["정답", "해설"]):
                break
            current_block.append(line)

    if expected > 100 and current_block:
        questions[100] = parse_question_block(current_block)

    return questions


def extract_answers(lines: List[str]) -> Dict[int, int]:
    answers: Dict[int, int] = {}
    for line in lines:
        s = line.strip()
        if not s or not re.match(r"^\d{1,3}\s*[①②③④]", s):
            continue
        for m in re.finditer(r"(?<!\d)(\d{1,3})\s*([①②③④])(?!\d)", s):
            number = int(m.group(1))
            if 1 <= number <= 100 and number not in answers:
                answers[number] = MARKER_TO_NUM[m.group(2)]
    return answers


def parse_exam(pdf_path: Path, meta: ExamMeta) -> Dict[str, object]:
    text = "\n".join((page.extract_text() or "") for page in PdfReader(str(pdf_path)).pages)
    lines = normalize_lines(text.splitlines())

    questions = extract_questions(lines)
    answers = extract_answers(lines)

    missing_q = [i for i in range(1, 101) if i not in questions]
    missing_a = [i for i in range(1, 101) if i not in answers]
    if missing_q or missing_a:
        raise RuntimeError(
            f"Parse failed for {meta.exam_id}: missing_q={missing_q[:10]} missing_a={missing_a[:10]}"
        )

    records = []
    for i in range(1, 101):
        q = questions[i]
        options = q["options"]
        if any(not opt for opt in options):
            raise RuntimeError(f"Question {i} has empty options in {meta.exam_id}")

        records.append(
            {
                "number": i,
                "text": q["text"],
                "options": options,
                "answer": answers[i],
            }
        )

    return {
        "id": meta.exam_id,
        "title": meta.title,
        "year": meta.year,
        "round": meta.round_no,
        "durationMinutes": 150,
        "questionCount": 100,
        "questions": records,
    }


def main() -> None:
    project_root = Path(__file__).resolve().parent.parent
    source_dir = project_root.parent
    output_dir = project_root / "src" / "main" / "resources" / "exams"
    output_dir.mkdir(parents=True, exist_ok=True)

    index: List[Dict[str, object]] = []
    for meta in EXAMS:
        pdf_path = source_dir / meta.file_name
        if not pdf_path.exists():
            raise FileNotFoundError(f"PDF not found: {pdf_path}")

        exam_data = parse_exam(pdf_path, meta)
        file_name = f"{meta.exam_id}.json"
        out_path = output_dir / file_name
        with out_path.open("w", encoding="utf-8") as f:
            json.dump(exam_data, f, ensure_ascii=False, indent=2)

        index.append(
            {
                "id": exam_data["id"],
                "title": exam_data["title"],
                "year": exam_data["year"],
                "round": exam_data["round"],
                "durationMinutes": exam_data["durationMinutes"],
                "questionCount": exam_data["questionCount"],
                "file": file_name,
            }
        )
        print(f"generated: {out_path}")

    with (output_dir / "index.json").open("w", encoding="utf-8") as f:
        json.dump({"exams": index}, f, ensure_ascii=False, indent=2)

    print(f"generated: {output_dir / 'index.json'}")


if __name__ == "__main__":
    main()
