const LOCALES = { en: 'en-GB', ru: 'ru-RU', az: 'az' }
const loc = (lang) => LOCALES[lang] || 'en-GB'

const AZ_MONTHS = ['yanvar', 'fevral', 'mart', 'aprel', 'may', 'iyun', 'iyul', 'avqust', 'sentyabr', 'oktyabr', 'noyabr', 'dekabr']
const AZ_MONTHS_SHORT = ['yan', 'fev', 'mar', 'apr', 'may', 'iyn', 'iyl', 'avq', 'sen', 'okt', 'noy', 'dek']
const AZ_UNITS = { minute: 'dəq', hour: 'saat', day: 'gün' }

const parse = (d) => (typeof d === 'string' && d.length === 10 ? new Date(`${d}T00:00:00`) : new Date(d))

function relative(lang, value, unit) {
  if (lang !== 'az') return new Intl.RelativeTimeFormat(loc(lang), { numeric: 'auto', style: 'short' }).format(value, unit)
  if (unit === 'second') return 'indicə'
  if (unit === 'day' && Math.abs(value) === 1) return value < 0 ? 'dünən' : 'sabah'
  return `${Math.abs(value)} ${AZ_UNITS[unit]} ${value < 0 ? 'əvvəl' : 'sonra'}`
}

function azDate(date, opts) {
  const medium = opts.dateStyle === 'medium'
  const parts = []
  if (opts.day || medium) parts.push(date.getDate())
  if (opts.month === 'long') parts.push(AZ_MONTHS[date.getMonth()])
  else if (opts.month || medium) parts.push(AZ_MONTHS_SHORT[date.getMonth()])
  if (opts.year || medium) parts.push(date.getFullYear())
  return parts.join(' ')
}

export function timeAgo(iso, lang) {
  const diff = (new Date(iso).getTime() - Date.now()) / 1000
  const abs = Math.abs(diff)
  if (abs < 45) return relative(lang, 0, 'second')
  if (abs < 3600) return relative(lang, Math.round(diff / 60), 'minute')
  if (abs < 86400) return relative(lang, Math.round(diff / 3600), 'hour')
  if (abs < 604800) return relative(lang, Math.round(diff / 86400), 'day')
  return fmtDate(iso, lang)
}

export function fmtDate(d, lang, opts = { day: 'numeric', month: 'short' }) {
  if (!d) return ''
  if (lang === 'az') return azDate(parse(d), opts)
  return new Intl.DateTimeFormat(loc(lang), opts).format(parse(d))
}

export function fmtTime(d, lang) {
  return new Intl.DateTimeFormat(loc(lang), { hour: '2-digit', minute: '2-digit' }).format(new Date(d))
}

export function dayKey(d) {
  const x = new Date(d)
  return `${x.getFullYear()}-${x.getMonth()}-${x.getDate()}`
}

export function daysUntil(date) {
  if (!date) return null
  const d = parse(date)
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return Math.round((d - today) / 86400000)
}

export const fullName = (u) => (u ? `${u.firstName || ''} ${u.lastName || ''}`.trim() : '')

export function fmtSize(bytes) {
  if (!bytes) return ''
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

const KNOWN_SITES = [
  [/(^|\.)(drive|docs)\.google\.com$/, 'Google Drive'],
  [/(^|\.)github\.com$/, 'GitHub'],
  [/(^|\.)figma\.com$/, 'Figma'],
  [/(^|\.)notion\.(so|site)$/, 'Notion'],
  [/(^|\.)dropbox\.com$/, 'Dropbox'],
  [/(^|\.)(youtube\.com|youtu\.be)$/, 'YouTube'],
  [/(^|\.)loom\.com$/, 'Loom'],
]

export function linkLabel(url) {
  try {
    const u = new URL(url)
    const host = u.hostname.replace(/^www\./, '')
    const path = (u.pathname + u.search).replace(/\/$/, '')
    const short = host + (path.length > 30 ? `${path.slice(0, 30)}…` : path)
    const known = KNOWN_SITES.find(([re]) => re.test(host))
    return known ? `${known[1]} · ${short}` : short
  } catch {
    return url
  }
}

const BASES = {
  linkedin: 'https://www.linkedin.com/in/',
  github: 'https://github.com/',
  instagram: 'https://instagram.com/',
}

export function socialHref(kind, value) {
  const v = (value || '').trim()
  if (!v || v === '@') return null
  if (/^https?:\/\//i.test(v)) return v
  if (kind === 'website' || /\.[a-z]{2,}\//i.test(v)) return `https://${v.replace(/^\/+/, '')}`
  const handle = v.replace(/^@/, '').replace(/^in\//i, '').replace(/\/+$/, '')
  return BASES[kind] + handle
}
