# 정보처리기사 CBT 모의시험 (Java + Web)

2024년 1/2/3회 정보처리기사 필기 기출문제를 기반으로 만든 CBT 모의시험 프로젝트입니다.  
이 저장소에는 두 버전이 함께 들어 있습니다.

- `ipt-cbt-java`: Java Swing 데스크톱 버전
- `ipt-cbt-web`: React(Vite) 웹 버전

## 1. 프로젝트 구성

```text
ipt-cbt/
├─ ipt-cbt-java/   # Java Swing 앱 (Maven)
└─ ipt-cbt-web/    # React 웹 앱 (Vite)
```

## 2. 버전별 요약

| 구분 | Java 버전 (`ipt-cbt-java`) | Web 버전 (`ipt-cbt-web`) |
|---|---|---|
| UI | Swing 데스크톱 | 브라우저 기반 |
| 실행 | `run.sh` 또는 `mvn package` 후 `java -jar` | `run.sh` 또는 `npm run dev` |
| 시험 기능 | 회차 선택, 답안 선택, 타이머, 채점 | 회차 선택, 답안 선택, 타이머, 채점 |
| 복기 기능 | 결과/오답 목록 중심 | 같은 화면에서 정오답+해설 복기 |
| 우측 답안지 | 1~100 네비게이션 | 과목별(1~20 / 21~40 / ... / 81~100) |

## 3. 공통 데이터 구조

두 버전 모두 JSON 기반 시험 데이터를 사용합니다.

- 회차 인덱스: `index.json`
- 개별 회차: `2024-1.json`, `2024-2.json`, `2024-3.json`
- 문항 필드:
  - `number`: 문제 번호
  - `text`: 문제 본문
  - `options`: 4지선다 보기
  - `answer`: 정답 번호(1~4)
  - `explanation`: 해설 (복기 화면에서 사용)

## 4. 빠른 실행

### 4-1. Java Swing 버전 실행

요구사항:

- JDK 21
- Maven

```bash
cd ipt-cbt-java
./run.sh
```

수동 실행:

```bash
cd ipt-cbt-java
mvn clean package
java -jar target/ipt-cbt-java-1.0.0.jar
```

### 4-2. React Web 버전 실행

요구사항:

- Node.js 18+ (권장 20+)

```bash
cd ipt-cbt-web
./run.sh
```

또는:

```bash
cd ipt-cbt-web
npm install
npm run dev
```

- 기본 주소: `http://localhost:5173/`
- `run.sh` 사용 시 고정 주소: `http://127.0.0.1:4173/`

## 5. 구현 설명

### 5-1. Java 버전 구현 방식

핵심 파일:

- `ipt-cbt-java/src/main/java/com/kmg/cbt/CbtApplication.java`

구현 포인트:

- 시험 목록/회차 데이터 로드 (`src/main/resources/exams/*.json`)
- 100문항 답안 상태 관리
- 카운트다운 타이머(150분)
- 제출 시 자동 채점:
  - 정답 수
  - 점수(백분율)
  - 오답/미응답 문항 목록

### 5-2. Web 버전 구현 방식

핵심 파일:

- `ipt-cbt-web/src/App.jsx`
- `ipt-cbt-web/src/index.css`

상태 전이:

- `select` (회차 선택) -> `exam` (응시) -> `review` (복기)

구현 포인트:

- 우측 과목별 답안지(20문항 단위 5개 과목)
- 검토표시/첫 미응답/다음 검토표시 이동
- 시간 만료 시 자동 제출
- 제출 후 같은 화면에서 복기:
  - 정답/오답/미응답 색상 표시
  - 내 답 vs 정답 비교
  - 해설 표시
  - 첫/다음 오답 이동

## 6. 데이터 생성(원본 PDF -> JSON)

문항/정답 기본 추출 스크립트:

- `ipt-cbt-java/tools/extract_exams.py`

역할:

- PDF 텍스트 추출
- 문제/보기(①②③④) 파싱
- 정답표 파싱
- 100문항 검증 후 JSON 생성

생성 위치(Java 기준):

- `ipt-cbt-java/src/main/resources/exams/`

웹 버전은 동일 포맷 데이터를 `ipt-cbt-web/public/exams/`에서 사용합니다.

## 7. 빌드 명령

### 7-1. Java

```bash
cd ipt-cbt-java
mvn clean package
```

### 7-2. Web

```bash
cd ipt-cbt-web
npm run build
npm run preview
```

## 8. 현재 한계

- 문제 텍스트가 PDF 기반 추출이라, 일부 코드/표/그림 문항은 원본 레이아웃이 깨질 수 있습니다.
- 실제 CBT와 최대한 유사하게 하려면 문항별 원본 크롭 이미지 자산을 병행하는 방식이 가장 안정적입니다.

