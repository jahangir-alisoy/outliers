import { fmtDate } from './format.js'

export const LEVEL_XP = 100

export const levelOf = (xp = 0) => ({ level: Math.floor(xp / LEVEL_XP) + 1, into: xp % LEVEL_XP })

export const percent = (done, total) => (total > 0 ? Math.round((done / total) * 100) : 0)

export const isoToday = () => new Date().toLocaleDateString('en-CA')

export function addDays(iso, n) {
  const d = new Date(`${iso}T00:00:00`)
  d.setDate(d.getDate() + n)
  return d.toLocaleDateString('en-CA')
}

export function whenText(t, lang, event) {
  if (event.status === 'UPCOMING') return t('events.starts', { date: fmtDate(event.startDate, lang) })
  if (event.status === 'ENDED') return t('events.endedOn', { date: fmtDate(event.endDate, lang) })
  return event.endDate ? t('events.until', { date: fmtDate(event.endDate, lang) }) : t('events.ongoing')
}

const TEMPLATE_STEPS = [
  ['s1', 'ONCE', 20],
  ['s2', 'ONCE', 20],
  ['s3', 'ONCE', 30],
  ['s4', 'ONCE', 30],
  ['s5', 'ONCE', 40],
  ['s6', 'DAILY', 10],
  ['s7', 'DAILY', 10],
]

export const linkedInTemplate = (t) => ({
  title: t('events.tpl.title'),
  description: t('events.tpl.description'),
  icon: 'rocket',
  steps: TEMPLATE_STEPS.map(([key, kind, xp]) => ({ title: t(`events.tpl.${key}`), kind, xp })),
})
