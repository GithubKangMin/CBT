# 정보처리기사 CBT Web (React)

큐넷 CBT 흐름을 참고해 만든 정보처리기사 필기(2024년 1/2/3회) 웹 모의응시 앱입니다.
단순 문제 풀이가 아니라, 제출 후 같은 화면에서 바로 복기(정오답/해설 확인)까지 가능하도록 구현했습니다.

## 1) 프로젝트 개요

- 프로젝트 경로:
  `/Users/kmg/Library/CloudStorage/OneDrive-가톨릭대학교/정보처리기사/ipt-cbt/ipt-cbt-web`
- 프레임워크: `React + Vite`
- 데이터 위치: `public/exams/index.json`, `public/exams/2024-1.json`, `public/exams/2024-2.json`, `public/exams/2024-3.json`

## 2) 주요 기능

- 회차 선택 후 시험 시작 (2024-1, 2024-2, 2024-3)
- CBT형 화면 구조
  - 상단: 시험명, 진행 상태, 타이머
  - 좌측: 문제 본문/보기/문항 조작 버튼
  - 우측: 과목별 답안지(1~20, 21~40, 41~60, 61~80, 81~100)
- 시험 중 기능
  - 답 선택, 답안 지우기
  - 검토표시 토글
  - 첫 미응답 이동, 다음 검토표시 이동
- 제출/시간 종료 후 복기 모드
  - 문항별 정답/오답/미응답 시각화
  - 내 답 vs 정답 표시
  - 해당 문항 해설 표시
  - 첫/다음 오답 문항 이동
- 자동 제출
  - 남은 시간이 0이 되면 자동으로 채점 및 복기 모드 전환

## 3) 구현 방식 (핵심 설계)

### 3-1. 상태 전이 구조

앱은 `src/App.jsx`에서 아래 3개 모드로 동작합니다.

- `select`: 회차 선택 화면
- `exam`: 실제 풀이 화면
- `review`: 채점 후 복기 화면

모드 전환 흐름:

1. `select`에서 회차 선택 후 `onStart()`
2. 시험 JSON 로드 + 답안/검토 상태 초기화 + 타이머 시작 → `exam`
3. `onSubmit()` 또는 시간 만료 시 `evaluateExam()` 실행 → `review`
4. 복기 종료 후 `시험 선택으로` 버튼으로 `select` 복귀

### 3-2. 상태값(State) 구성

`src/App.jsx`의 핵심 상태:

- `index`: 시험 목록 (`/exams/index.json`)
- `selectedId`: 선택 회차 ID
- `exam`: 현재 시험 데이터
- `current`: 현재 문제 인덱스
- `answers`: 사용자 답안 배열 (`0`은 미응답)
- `marked`: 검토표시 배열 (`boolean`)
- `endAt`, `now`: 타이머 계산용 시간
- `result`: 채점 결과 (`correct`, `answered`, `score`, `subjectStats`, `wrong`)
- `mode`: `select | exam | review`

### 3-3. 채점 로직

`evaluateExam(exam, answers, marked)`에서 전체 점수와 과목 통계를 계산합니다.

- 총 정답 수/응답 수 계산
- 과목별(`20문항 단위`) 정답률 집계
- 오답/미응답 목록 생성 (`wrong`)
- 최종 점수 계산: `정답 수 * 100 / 100`

복기 화면에서는 현재 문항 기준으로:

- `정답`: 선택값 == 정답
- `오답`: 선택값 != 정답 (단, 0 제외)
- `미응답`: 선택값 == 0

으로 분류해 UI를 다르게 표시합니다.

### 3-4. 타이머/자동 제출

- `endAt = 시작시각 + durationMinutes`
- `setInterval(1초)`로 현재시간 갱신
- `now >= endAt`이면 `onSubmit(true)` 실행
- 중복 제출 방지를 위해 `timeoutSubmittedRef` 사용

### 3-5. 과목별 답안지 구성

과목 분할 함수:

- `subjectOf(index) = Math.floor(index / 20)`

즉 100문항을 20문항씩 5개 과목 그룹으로 나눕니다.
우측 패널에서 과목별로 버튼 그리드를 생성해 실제 CBT처럼 문항 탐색이 가능합니다.

### 3-6. 복기 UI 설계

복기 모드(`mode === review`)에서는 같은 화면을 유지하면서 상태만 바꿉니다.

- 보기 라벨 스타일:
  - 정답 보기 강조
  - 사용자가 틀리게 고른 보기 강조
- 우측 답안지 스타일:
  - `correct-review` / `wrong-review` / `empty`
- 문제 하단 복기 박스:
  - 내 답, 정답, 해설 출력

## 4) 화면 스타일(CSS) 구현 포인트

`src/index.css`에서 큐넷 느낌을 맞추기 위해 다음을 적용했습니다.

- 컬러 토큰(`:root` CSS 변수)로 전체 테마 일관성 유지
- 상단 바(짙은 네이비) + 본문(밝은 배경) 대비
- 답안지 상태별 색상 분리(현재/응답/검토/정답/오답/미응답)
- 모바일 대응 미디어쿼리
  - `1200px` 이하: 우측 답안지를 아래로 배치
  - `720px` 이하: 글자/패딩/그리드 축소

## 5) 데이터 구조

### 5-1. 시험 목록 (`public/exams/index.json`)

```json
{
  "exams": [
    {
      "id": "2024-1",
      "title": "2024년 1회 필기",
      "durationMinutes": 150,
      "questionCount": 100,
      "file": "2024-1.json"
    }
  ]
}
```

### 5-2. 개별 회차 (`public/exams/2024-1.json`)

```json
{
  "id": "2024-1",
  "title": "2024년 1회 필기",
  "durationMinutes": 150,
  "questionCount": 100,
  "questions": [
    {
      "number": 1,
      "text": "문제 본문",
      "options": ["보기1", "보기2", "보기3", "보기4"],
      "answer": 2,
      "explanation": "해설"
    }
  ]
}
```

필드 의미:

- `text`: 문제 본문(줄바꿈 포함 가능)
- `options`: 4지선다 보기
- `answer`: 정답 번호(1~4)
- `explanation`: 복기용 해설 텍스트

## 6) 데이터 생성 파이프라인

문항/보기/정답 기본 추출은 Python 스크립트로 처리합니다.

- 스크립트:
  `/Users/kmg/Library/CloudStorage/OneDrive-가톨릭대학교/정보처리기사/ipt-cbt/ipt-cbt-java/tools/extract_exams.py`
- 입력: 원본 PDF 3개(2024년 1/2/3회)
- 처리:
  - PDF 텍스트 추출
  - 문제 시작 라인 탐지
  - 보기 마커(①②③④) 파싱
  - 정답표 파싱
  - `100문항` 검증 후 JSON 생성

참고:

- 현재 웹 앱은 `public/exams/*.json`을 그대로 사용합니다.
- 해설(`explanation`) 품질은 원본 데이터 품질에 의존합니다.

## 7) 로컬 실행 방법

### 7-1. 개발 서버 실행

```bash
cd "/Users/kmg/Library/CloudStorage/OneDrive-가톨릭대학교/정보처리기사/ipt-cbt/ipt-cbt-web"
npm install
npm run dev
```

- 기본 주소: `http://localhost:5173/`

### 7-2. 원클릭 실행 (`run.sh`)

```bash
cd "/Users/kmg/Library/CloudStorage/OneDrive-가톨릭대학교/정보처리기사/ipt-cbt/ipt-cbt-web"
./run.sh
```

- 고정 주소: `http://127.0.0.1:4173/`
- `node_modules`가 없으면 `npm install`을 먼저 수행합니다.

### 7-3. 빌드/미리보기

```bash
npm run build
npm run preview
```

## 8) 디렉터리 구조

```text
ipt-cbt-web/
├─ public/
│  └─ exams/
│     ├─ index.json
│     ├─ 2024-1.json
│     ├─ 2024-2.json
│     └─ 2024-3.json
├─ src/
│  ├─ App.jsx        # 상태 관리, 채점, UI 렌더링
│  ├─ index.css      # CBT 스타일
│  └─ main.jsx       # React 진입점
├─ run.sh
├─ package.json
└─ README.md
```

## 9) 한계와 개선 포인트

- 현재 데이터는 텍스트 중심이라, 복잡한 표/그림/코드 블록은 원본 형태가 깨질 수 있습니다.
- 실제 CBT와 더 유사하게 하려면 문항별 원본 크롭 이미지 자산을 병행하는 방식이 가장 안정적입니다.
- 회차 추가 시에는 JSON 스키마(`questions[].number/text/options/answer/explanation`)를 동일하게 유지하면 바로 확장 가능합니다.
