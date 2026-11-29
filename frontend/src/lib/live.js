import { useEffect, useRef } from 'react'
import { API_URL, token } from './api.js'

const MAX_DELAY = 15000
const STALE_MS = 60000
const CHECK_MS = 10000
const listeners = new Map()
let session = null

const emit = (type, data) => listeners.get(type)?.forEach((fn) => fn(data))

function parse(block) {
  let type = 'message'
  const data = []
  for (const line of block.split('\n')) {
    if (line.startsWith('event:')) type = line.slice(6).trim()
    else if (line.startsWith('data:')) data.push(line.slice(5).trimStart())
  }
  if (data.length === 0) return
  try {
    emit(type, JSON.parse(data.join('\n')))
  } catch {
    emit(type, null)
  }
}

async function connect(s) {
  s.controller = new AbortController()
  s.retry = null
  let status = 0
  try {
    const res = await fetch(`${API_URL}/api/live`, {
      headers: { Authorization: `Bearer ${token.get()}`, Accept: 'text/event-stream' },
      cache: 'no-store',
      signal: s.controller.signal,
    })
    status = res.status
    if (!res.ok || !res.body) throw new Error(String(status))
    s.attempt = 0
    s.seen = Date.now()
    emit('open')
    const reader = res.body.pipeThrough(new TextDecoderStream()).getReader()
    let buffer = ''
    for (;;) {
      const { value, done } = await reader.read()
      if (done) break
      s.seen = Date.now()
      buffer += value.replace(/\r/g, '')
      let end = buffer.indexOf('\n\n')
      while (end >= 0) {
        parse(buffer.slice(0, end))
        buffer = buffer.slice(end + 2)
        end = buffer.indexOf('\n\n')
      }
    }
  } catch {
    s.seen = 0
  }
  s.seen = 0
  if (s.stopped || status === 401) return
  emit('close')
  const delay = Math.min(MAX_DELAY, 1000 * 2 ** s.attempt)
  s.attempt += 1
  s.retry = setTimeout(() => {
    if (!s.stopped) connect(s)
  }, delay)
}

function checkStale(s) {
  if (!s.stopped && s.seen && Date.now() - s.seen > STALE_MS) s.controller?.abort()
}

function wake(s) {
  if (s.stopped || document.hidden) return
  if (s.retry) {
    clearTimeout(s.retry)
    s.attempt = 0
    connect(s)
  } else {
    checkStale(s)
  }
}

export function startLive() {
  stopLive()
  const s = { stopped: false, attempt: 0, seen: 0, retry: null, controller: null }
  s.watchdog = setInterval(() => checkStale(s), CHECK_MS)
  s.wake = () => wake(s)
  window.addEventListener('online', s.wake)
  document.addEventListener('visibilitychange', s.wake)
  session = s
  connect(s)
}

export function stopLive() {
  const s = session
  if (!s) return
  session = null
  s.stopped = true
  clearTimeout(s.retry)
  clearInterval(s.watchdog)
  window.removeEventListener('online', s.wake)
  document.removeEventListener('visibilitychange', s.wake)
  s.controller?.abort()
}

export function onLive(type, fn) {
  if (!listeners.has(type)) listeners.set(type, new Set())
  listeners.get(type).add(fn)
  return () => listeners.get(type).delete(fn)
}

export function useLive(type, handler) {
  const ref = useRef(handler)
  ref.current = handler
  useEffect(() => onLive(type, (data) => ref.current(data)), [type])
}
