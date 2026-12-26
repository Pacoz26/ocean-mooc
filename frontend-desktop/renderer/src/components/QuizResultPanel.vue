<script setup lang="ts">
import type { QuizSubmissionResult } from '../api'
import {
  correctAnswerText,
  formatQuizDateTime,
  formatQuizScore,
  selectedAnswerText
} from '../quiz'

defineProps<{
  result: QuizSubmissionResult
}>()

function typeLabel(type: string): string {
  return type === 'SINGLE' ? '单选题' : '判断题'
}
</script>

<template>
  <section class="result-panel" data-testid="quiz-result">
    <header class="result-head">
      <div>
        <h2>交卷结果</h2>
        <p class="meta">
          {{ result.chapterTitle || `章节 #${result.chapterId}` }} · quiz #{{ result.quizId }}
        </p>
      </div>
      <div class="score-box">
        <strong data-testid="result-score">
          {{ formatQuizScore(result.score) }} / {{ formatQuizScore(result.maxScore) }}
        </strong>
        <span data-testid="result-attempt">第 {{ result.attemptNumber }} 次提交</span>
        <span class="meta">提交于 {{ formatQuizDateTime(result.submittedAt) }}</span>
      </div>
    </header>

    <p class="hint">
      以下为本次提交的不可变快照：题干、选项、你的答案、标准答案、解析与得分。
    </p>

    <article
      v-for="(answer, index) in result.answers"
      :key="answer.questionId"
      class="answer-card"
      :class="answer.correct ? 'correct' : 'wrong'"
      :data-testid="`result-question-${index}`"
    >
      <header class="answer-head">
        <div>
          <strong>第 {{ index + 1 }} 题</strong>
          <span class="meta">{{ typeLabel(answer.type) }} · 分值 {{ formatQuizScore(answer.score) }}</span>
        </div>
        <div class="answer-status">
          <span class="badge" :class="answer.correct ? 'ok' : 'bad'">
            {{ answer.correct ? '答对' : '答错' }}
          </span>
          <span>得分 {{ formatQuizScore(answer.earnedScore) }} / {{ formatQuizScore(answer.score) }}</span>
        </div>
      </header>

      <p class="stem">{{ answer.stem }}</p>

      <ul v-if="answer.options.length" class="options">
        <li
          v-for="option in answer.options"
          :key="option.optionId"
          :class="{ correct: option.correct, selected: option.optionId === answer.selectedOptionId }"
        >
          <span class="option-id">{{ option.optionId }}</span>
          <span>{{ option.text }}</span>
          <span v-if="option.correct" class="mark correct-mark">✓ 正确答案</span>
          <span v-if="option.optionId === answer.selectedOptionId" class="mark selected-mark">
            你的选择
          </span>
        </li>
      </ul>

      <dl class="answer-meta">
        <div>
          <dt>你的答案</dt>
          <dd data-testid="result-selected-answer">{{ selectedAnswerText(answer) }}</dd>
        </div>
        <div>
          <dt>标准答案</dt>
          <dd data-testid="result-correct-answer">{{ correctAnswerText(answer) }}</dd>
        </div>
      </dl>

      <p class="explanation" data-testid="result-explanation">
        <strong>解析：</strong>{{ answer.explanation || '（本题未填写解析）' }}
      </p>
    </article>
  </section>
</template>

<style scoped>
.result-panel {
  display: flex;
  flex-direction: column;
  gap: 0.9rem;
}

.result-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}

.result-head h2 {
  margin: 0;
  font-size: 1.1rem;
}

.score-box {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 0.15rem;
}

.score-box strong {
  font-size: 1.35rem;
  color: var(--accent);
}

.meta {
  color: var(--muted);
  font-size: 0.78rem;
}

.hint {
  margin: 0;
  font-size: 0.82rem;
  color: var(--muted);
}

.answer-card {
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.8rem;
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  background: #fbfdfd;
}

.answer-card.correct {
  border-color: #b9dfd2;
}

.answer-card.wrong {
  border-color: #efc8c2;
}

.answer-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}

.answer-status {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  font-size: 0.82rem;
}

.badge {
  padding: 0.1rem 0.45rem;
  border-radius: 999px;
  font-size: 0.75rem;
}

.badge.ok {
  background: var(--success-soft);
  color: var(--success);
}

.badge.bad {
  background: var(--danger-soft);
  color: var(--danger);
}

.stem {
  margin: 0;
  font-weight: 600;
}

.options {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
}

.options li {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
  padding: 0.35rem 0.5rem;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 0.84rem;
  background: #fff;
}

.options li.correct {
  border-color: #b9dfd2;
  background: var(--success-soft);
}

.options li.selected {
  box-shadow: inset 3px 0 0 var(--accent);
}

.option-id {
  min-width: 2rem;
  text-align: center;
  font-size: 0.76rem;
  color: var(--muted);
  background: #edf3f5;
  border-radius: 4px;
  padding: 0.1rem 0.25rem;
}

.mark {
  font-size: 0.74rem;
  font-weight: 600;
}

.correct-mark {
  color: var(--success);
}

.selected-mark {
  color: var(--accent);
}

.answer-meta {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 0.5rem;
  margin: 0;
  font-size: 0.84rem;
}

.answer-meta dt {
  color: var(--muted);
  font-size: 0.78rem;
}

.answer-meta dd {
  margin: 0.1rem 0 0;
  font-weight: 600;
}

.explanation {
  margin: 0;
  font-size: 0.84rem;
  color: var(--fg);
}
</style>
