import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { flushSync } from 'react-dom'
import { read, write } from './lib/storage.js'

const ThemeContext = createContext(null)
export const useTheme = () => useContext(ThemeContext)

const darkQuery = () => window.matchMedia('(prefers-color-scheme: dark)')

function apply(resolved) {
  document.documentElement.dataset.theme = resolved
  const meta = document.querySelector('meta[name="theme-color"]')
  if (meta) meta.setAttribute('content', resolved === 'dark' ? '#07080a' : '#eceef1')
}

export function ThemeProvider({ children }) {
  const [theme, setThemeState] = useState(() => read('outliers.theme') || 'system')
  const [systemDark, setSystemDark] = useState(() => darkQuery().matches)

  useEffect(() => {
    const mq = darkQuery()
    const onChange = () => setSystemDark(mq.matches)
    mq.addEventListener('change', onChange)
    return () => mq.removeEventListener('change', onChange)
  }, [])

  const resolved = theme === 'system' ? (systemDark ? 'dark' : 'light') : theme

  useEffect(() => {
    apply(resolved)
  }, [resolved])

  const setTheme = useCallback(
    (next) => {
      setThemeState(next)
      write('outliers.theme', next)
      apply(next === 'system' ? (systemDark ? 'dark' : 'light') : next)
    },
    [systemDark],
  )

  /** Toggle light/dark with a circular reveal from the click point (View Transitions where supported). */
  const toggle = useCallback(
    (event) => {
      const next = resolved === 'dark' ? 'light' : 'dark'
      const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches
      if (!document.startViewTransition || reduce || !event) {
        setTheme(next)
        return
      }
      const x = event.clientX ?? window.innerWidth / 2
      const y = event.clientY ?? 0
      const r = Math.hypot(Math.max(x, window.innerWidth - x), Math.max(y, window.innerHeight - y))
      const vt = document.startViewTransition(() => flushSync(() => setTheme(next)))
      vt.ready
        .then(() => {
          document.documentElement.animate(
            { clipPath: [`circle(0px at ${x}px ${y}px)`, `circle(${r}px at ${x}px ${y}px)`] },
            { duration: 520, easing: 'cubic-bezier(.22,1,.36,1)', pseudoElement: '::view-transition-new(root)' },
          )
        })
        .catch(() => {})
    },
    [resolved, setTheme],
  )

  const value = useMemo(() => ({ theme, resolved, setTheme, toggle }), [theme, resolved, setTheme, toggle])
  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>
}
