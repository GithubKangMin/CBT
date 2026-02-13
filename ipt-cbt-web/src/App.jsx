import { useCallback, useEffect, useMemo, useRef, useState } from 'react'

const SUBJECTS = [
  '소프트웨어 설계',
  '소프트웨어 개발',
  '데이터베이스 구축',
  '프로그래밍 언어 활용',
  '정보시스템 구축관리',
]

const MARKERS = ['-', '①', '②', '③', '④']

function formatRemain(ms) {
  const sec = Math.max(0, Math.floor(ms / 1000))
  const mm = String(Math.floor(sec / 60)).padStart(2, '0')
  const ss = String(sec % 60).padStart(2, '0')
  return `${mm}:${ss}`
}

function subjectOf(index) {
  return Math.floor(index / 20)
}

function evaluateExam(exam, answers, marked) {
  let correct = 0
  let answered = 0
  const wrong = []
  const subjectStats = SUBJECTS.map((name, idx) => ({
    name,
    start: idx * 20 + 1,
    end: idx * 20 + 20,
    total: 0,
    answered: 0,
    correct: 0,
  }))

  exam.questions.forEach((q, idx) => {
    const selected = answers[idx]
    const subject = subjectStats[subjectOf(idx)]
    subject.total += 1

    if (selected !== 0) {
      answered += 1
      subject.answered += 1
    }

    if (selected === q.answer) {
      correct += 1
      subject.correct += 1
    } else {
      wrong.push({
        number: q.number,
        selected,
        answer: q.answer,
        marked: marked[idx],
      })
    }
  })

  return {
    correct,
    answered,
    total: exam.questionCount,
    score: (correct * 100) / exam.questionCount,
    wrong,
    subjectStats,
  }
}

function App() {
  const [index, setIndex] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const [selectedId, setSelectedId] = useState('')
  const [exam, setExam] = useState(null)
  const [mode, setMode] = useState('select') // select | exam | review

  const [current, setCurrent] = useState(0)
  const [answers, setAnswers] = useState([])
  const [marked, setMarked] = useState([])

  const [endAt, setEndAt] = useState(0)
  const [now, setNow] = useState(Date.now())

  const [result, setResult] = useState(null)
  const timeoutSubmittedRef = useRef(false)

  useEffect(() => {
    let cancelled = false
    async function loadIndex() {
      try {
        const res = await fetch('/exams/index.json')
        if (!res.ok) throw new Error('시험 인덱스를 불러오지 못했습니다.')
        const data = await res.json()
        if (!cancelled) {
          setIndex(data.exams ?? [])
          setSelectedId(data.exams?.[0]?.id ?? '')
          setLoading(false)
        }
      } catch (err) {
        if (!cancelled) {
          setError(err.message)
          setLoading(false)
        }
      }
    }
    loadIndex()
    return () => {
      cancelled = true
    }
  }, [])

  const onSubmit = useCallback((forced = false) => {
    if (!exam) return
    if (!forced && mode === 'exam') {
      const ok = window.confirm('제출하고 채점할까요?')
      if (!ok) return
    }

    const graded = evaluateExam(exam, answers, marked)
    graded.timedOut = forced
    setResult(graded)
    setMode('review')
  }, [exam, answers, marked, mode])

  useEffect(() => {
    if (mode !== 'exam') return
    const timer = setInterval(() => {
      const currentNow = Date.now()
      setNow(currentNow)
      if (currentNow >= endAt && !timeoutSubmittedRef.current && exam) {
        timeoutSubmittedRef.current = true
        onSubmit(true)
      }
    }, 1000)

    return () => clearInterval(timer)
  }, [mode, endAt, exam, onSubmit])

  const selectedMeta = useMemo(() => index.find((x) => x.id === selectedId), [index, selectedId])
  const remainMs = Math.max(0, endAt - now)
  const isReviewMode = mode === 'review'

  const answeredCount = useMemo(() => answers.filter((v) => v !== 0).length, [answers])
  const markedCount = useMemo(() => marked.filter(Boolean).length, [marked])

  const currentQuestion = exam?.questions[current] ?? null
  const currentSelected = answers[current] ?? 0
  const currentAnswer = currentQuestion?.answer ?? 0

  const currentStatus = useMemo(() => {
    if (!isReviewMode || !currentQuestion) return null
    if (currentSelected === 0) return 'unanswered'
    if (currentSelected === currentAnswer) return 'correct'
    return 'wrong'
  }, [isReviewMode, currentQuestion, currentSelected, currentAnswer])

  async function onStart() {
    if (!selectedMeta) return
    try {
      const res = await fetch(`/exams/${selectedMeta.file}`)
      if (!res.ok) throw new Error('시험 데이터를 불러오지 못했습니다.')
      const data = await res.json()

      setExam(data)
      setCurrent(0)
      setAnswers(Array(data.questionCount).fill(0))
      setMarked(Array(data.questionCount).fill(false))
      setResult(null)
      setMode('exam')
      setNow(Date.now())
      setEndAt(Date.now() + data.durationMinutes * 60 * 1000)
      timeoutSubmittedRef.current = false
    } catch (err) {
      setError(err.message)
    }
  }

  function onChoose(option) {
    if (mode !== 'exam') return
    setAnswers((prev) => {
      const next = [...prev]
      next[current] = option
      return next
    })
  }

  function onClear() {
    if (mode !== 'exam') return
    setAnswers((prev) => {
      const next = [...prev]
      next[current] = 0
      return next
    })
  }

  function onToggleMark() {
    if (mode !== 'exam') return
    setMarked((prev) => {
      const next = [...prev]
      next[current] = !next[current]
      return next
    })
  }

  function move(delta) {
    setCurrent((prev) => {
      const next = prev + delta
      if (!exam) return prev
      if (next < 0 || next >= exam.questionCount) return prev
      return next
    })
  }

  function goFirstUnanswered() {
    const idx = answers.findIndex((v) => v === 0)
    if (idx === -1) {
      window.alert('모든 문항에 응답했습니다.')
      return
    }
    setCurrent(idx)
  }

  function goNextMarked() {
    if (!exam) return
    for (let i = 1; i <= marked.length; i += 1) {
      const idx = (current + i) % marked.length
      if (marked[idx]) {
        setCurrent(idx)
        return
      }
    }
    window.alert('검토표시 문항이 없습니다.')
  }

  function goFirstWrong() {
    if (!exam) return
    const idx = exam.questions.findIndex((q, i) => answers[i] !== q.answer)
    if (idx === -1) {
      window.alert('오답/미응답 문항이 없습니다.')
      return
    }
    setCurrent(idx)
  }

  function goNextWrong() {
    if (!exam) return
    for (let i = 1; i <= exam.questionCount; i += 1) {
      const idx = (current + i) % exam.questionCount
      if (answers[idx] !== exam.questions[idx].answer) {
        setCurrent(idx)
        return
      }
    }
    window.alert('오답/미응답 문항이 없습니다.')
  }

  function onStop() {
    const ok = window.confirm('시험을 중단하고 선택 화면으로 돌아갈까요?\n(답안은 저장되지 않습니다)')
    if (!ok) return
    setMode('select')
    setExam(null)
    setResult(null)
  }

  function resetToSelect() {
    setMode('select')
    setExam(null)
    setResult(null)
  }

  function sheetClass(questionIdx) {
    const isCurrent = questionIdx === current
    const selected = answers[questionIdx]

    if (isReviewMode && exam) {
      let cls = 'sheet-btn '
      if (selected === 0) cls += 'empty '
      else if (selected === exam.questions[questionIdx].answer) cls += 'correct-review '
      else cls += 'wrong-review '
      if (isCurrent) cls += 'current '
      return cls.trim()
    }

    let cls = 'sheet-btn empty'
    if (selected !== 0) cls = 'sheet-btn answered'
    if (marked[questionIdx]) cls = 'sheet-btn marked'
    if (isCurrent) cls = 'sheet-btn current'
    return cls
  }

  if (loading) {
    return <div className="center-screen">시험 목록을 불러오는 중...</div>
  }

  if (error) {
    return <div className="center-screen error">오류: {error}</div>
  }

  if (mode === 'select') {
    return (
      <div className="page shell">
        <div className="hero-card">
          <h1>정보처리기사 CBT 모의응시</h1>
          <p>
            2024년 1/2/3회 기출을 큐넷 형태로 풀고, 제출 후 같은 화면에서 해설 복기까지 할 수 있습니다.
          </p>

          <div className="selector-box">
            <label htmlFor="exam-select">시험 회차 선택</label>
            <select
              id="exam-select"
              value={selectedId}
              onChange={(e) => setSelectedId(e.target.value)}
            >
              {index.map((item) => (
                <option key={item.id} value={item.id}>
                  {item.title} ({item.questionCount}문항, {item.durationMinutes}분)
                </option>
              ))}
            </select>
            <button type="button" className="start-btn" onClick={onStart}>
              시험 시작
            </button>
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="page exam-shell">
      <header className="exam-header">
        <div>
          <div className="title">{exam?.title}</div>
          <div className="meta">
            {isReviewMode && result
              ? `채점완료 · 정답 ${result.correct}/${result.total} · 점수 ${result.score.toFixed(2)}점`
              : `응답 ${answeredCount}/${exam?.questionCount ?? 0} · 검토표시 ${markedCount}`}
          </div>
        </div>
        <div className={`timer ${!isReviewMode && remainMs <= 10 * 60 * 1000 ? 'danger' : ''}`}>
          {isReviewMode ? '복기 모드' : `남은시간 ${formatRemain(remainMs)}`}
        </div>
      </header>

      <main className="exam-main">
        <section className="question-panel">
          <div className="question-top">
            <div className="question-no">
              {currentQuestion ? `${currentQuestion.number}번` : '-'}
            </div>
            <div className="question-subject">{SUBJECTS[subjectOf(current)]}</div>
          </div>

          {isReviewMode && result && (
            <div className="review-summary-inline">
              {result.timedOut && <span className="review-chip warn">시간 종료 자동 제출</span>}
              <span className="review-chip">응답 {result.answered}/{result.total}</span>
              <span className="review-chip">정답 {result.correct}/{result.total}</span>
              <span className="review-chip">점수 {result.score.toFixed(2)}점</span>
              <span className="review-chip">{result.score >= 60 ? '합격권' : '불합격권'}</span>
            </div>
          )}

          <div className="question-body">{currentQuestion?.text}</div>

          <div className="options">
            {(currentQuestion?.options ?? []).map((opt, idx) => {
              const optionNo = idx + 1
              const checked = answers[current] === optionNo
              const correctOption = currentQuestion?.answer === optionNo

              let extraClass = ''
              if (isReviewMode) {
                if (correctOption) extraClass = 'correct-answer'
                if (checked && answers[current] !== currentQuestion?.answer) extraClass = 'wrong-selected'
                if (checked && answers[current] === currentQuestion?.answer) extraClass = 'correct-selected'
              }

              return (
                <label key={`${current}-${optionNo}`} className={`option ${checked ? 'checked' : ''} ${extraClass}`.trim()}>
                  <input
                    type="radio"
                    name={`question-${current}`}
                    checked={checked}
                    disabled={isReviewMode}
                    onChange={() => onChoose(optionNo)}
                  />
                  <span className="marker">{MARKERS[optionNo]}</span>
                  <span>{opt}</span>
                </label>
              )
            })}
          </div>

          {isReviewMode && currentQuestion && (
            <div className={`review-box ${currentStatus || ''}`}>
              <div className="review-head">
                <strong>
                  {currentStatus === 'correct' && '정답'}
                  {currentStatus === 'wrong' && '오답'}
                  {currentStatus === 'unanswered' && '미응답'}
                </strong>
                <span>
                  내 답 {currentSelected === 0 ? '미응답' : MARKERS[currentSelected]} / 정답 {MARKERS[currentAnswer]}
                </span>
              </div>
              <div className="review-explanation">
                {currentQuestion.explanation?.trim() || '해설 데이터가 없습니다.'}
              </div>
            </div>
          )}

          <div className="question-controls">
            <button type="button" onClick={() => move(-1)}>이전 문제</button>
            <button type="button" onClick={() => move(1)}>다음 문제</button>

            {!isReviewMode && (
              <>
                <button type="button" onClick={onClear}>답안 지우기</button>
                <button type="button" className={marked[current] ? 'active' : ''} onClick={onToggleMark}>
                  {marked[current] ? '검토표시 해제' : '검토표시'}
                </button>
              </>
            )}

            {isReviewMode && (
              <>
                <button type="button" onClick={goFirstWrong}>첫 오답/미응답</button>
                <button type="button" onClick={goNextWrong}>다음 오답/미응답</button>
              </>
            )}
          </div>
        </section>

        <aside className="answer-sheet">
          <div className="legend">
            <span className="tag current">현재</span>
            {!isReviewMode && <span className="tag answered">응답</span>}
            {!isReviewMode && <span className="tag marked">검토</span>}
            {isReviewMode && <span className="tag correct">정답</span>}
            {isReviewMode && <span className="tag wrong">오답</span>}
            <span className="tag empty">미응답</span>
          </div>

          <div className="subject-groups">
            {SUBJECTS.map((name, subjectIdx) => {
              const start = subjectIdx * 20
              const end = start + 20
              return (
                <div key={name} className="subject-group">
                  <div className="subject-title">
                    {subjectIdx + 1}과목 {name} ({start + 1}~{end})
                  </div>
                  <div className="sheet-grid">
                    {Array.from({ length: 20 }).map((_, idx) => {
                      const questionIdx = start + idx
                      const selected = answers[questionIdx]

                      return (
                        <button
                          key={questionIdx}
                          type="button"
                          className={sheetClass(questionIdx)}
                          onClick={() => setCurrent(questionIdx)}
                        >
                          <span>{questionIdx + 1}</span>
                          <span>{MARKERS[selected] ?? '-'}</span>
                        </button>
                      )
                    })}
                  </div>
                </div>
              )
            })}
          </div>

          <div className="sheet-controls">
            {!isReviewMode && (
              <>
                <button type="button" onClick={goFirstUnanswered}>첫 미응답</button>
                <button type="button" onClick={goNextMarked}>검토표시 이동</button>
                <button type="button" onClick={onStop}>중단</button>
                <button type="button" className="submit" onClick={() => onSubmit(false)}>제출/채점</button>
              </>
            )}

            {isReviewMode && (
              <>
                <button type="button" onClick={goFirstWrong}>첫 오답/미응답</button>
                <button type="button" onClick={goNextWrong}>다음 오답/미응답</button>
                <button type="button" onClick={resetToSelect}>시험 선택으로</button>
              </>
            )}
          </div>
        </aside>
      </main>
    </div>
  )
}

export default App
