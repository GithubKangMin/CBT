# 정보처리기사 CBT 연습 프로그램 (Java)

2024년 1회/2회/3회 필기 기출문제를 문제 단위로 분리해,
실제 CBT 흐름처럼 풀고 제출 시 자동 채점/점수 계산까지 해주는 데스크톱 앱입니다.

## 기능

- 회차 선택: 2024년 1·2·3회
- 문제 풀이 UI:
  - 문제 번호 네비게이션(100문항)
  - 이전/다음 이동
  - 답안 선택 상태 표시
  - 남은 시간 카운트다운(150분)
- 제출/채점:
  - 정답 수, 점수(%) 계산
  - 오답/미응답 문항 목록 표시

## 실행 방법

```bash
cd "/Users/kmg/Library/CloudStorage/OneDrive-가톨릭대학교/정보처리기사/ipt-cbt-java"
./run.sh
```

또는 수동 실행:

```bash
mvn clean package
java -jar target/ipt-cbt-java-1.0.0.jar
```

## 데이터 재생성 (PDF 변경 시)

```bash
python3 -m pip install --user pypdf
python3 tools/extract_exams.py
```

생성 파일:

- `src/main/resources/exams/2024-1.json`
- `src/main/resources/exams/2024-2.json`
- `src/main/resources/exams/2024-3.json`
- `src/main/resources/exams/index.json`
