import test from 'node:test'
import assert from 'node:assert/strict'
import { parseQuestionOptions, formatQuestionOptions } from '../src/utils/options.js'

test('formats array-of-string options with letter labels', () => {
  assert.equal(formatQuestionOptions('["A选项","B选项"]'), 'A. A选项 | B. B选项')
})

test('formats array-of-object options without [object Object]', () => {
  const options = JSON.stringify([
    { label: 'A', content: '正确选项' },
    { key: 'B', value: '干扰项' }
  ])
  assert.equal(formatQuestionOptions(options), 'A. 正确选项 | B. 干扰项')
})

test('formats object-map options and tolerates invalid JSON', () => {
  assert.equal(formatQuestionOptions({ A: '甲', B: '乙' }), 'A. 甲 | B. 乙')
  assert.deepEqual(parseQuestionOptions('not-json'), [])
  assert.equal(formatQuestionOptions('not-json'), 'not-json')
})

test('parses nested object option values safely', () => {
  assert.deepEqual(parseQuestionOptions([{ key: 'C', value: { content: '嵌套内容' } }]), [
    { label: 'C', content: '嵌套内容' }
  ])
})
