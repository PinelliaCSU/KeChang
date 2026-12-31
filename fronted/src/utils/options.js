/**
 * 将题库/试卷中可能为字符串、数组、对象或非法 JSON 的选项统一解析为 [{ label, content }]。
 */
function optionContent(value) {
  if (value && typeof value === 'object') {
    return String(value.content ?? value.value ?? value.text ?? '')
  }
  return String(value ?? '')
}

export function parseQuestionOptions(options) {
  if (!options) return []
  let parsed = options
  if (typeof options === 'string') {
    try {
      parsed = JSON.parse(options)
    } catch {
      return []
    }
  }
  if (Array.isArray(parsed)) {
    return parsed.map((item, index) => {
      const fallbackLabel = String.fromCharCode(65 + index)
      if (item && typeof item === 'object') {
        return {
          label: String(item.label ?? item.key ?? fallbackLabel),
          content: optionContent(item.content ?? item.value ?? item.text ?? '')
        }
      }
      return { label: fallbackLabel, content: String(item ?? '') }
    })
  }
  if (parsed && typeof parsed === 'object') {
    return Object.entries(parsed).map(([label, content]) => ({
      label,
      content: optionContent(content)
    }))
  }
  return []
}

export function formatQuestionOptions(options, separator = ' | ') {
  const items = parseQuestionOptions(options)
  if (!items.length) return typeof options === 'string' ? options : ''
  return items.map(item => `${item.label}. ${item.content}`).join(separator)
}
