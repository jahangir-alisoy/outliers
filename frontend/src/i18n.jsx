import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import en from './locales/en.js'
import ru from './locales/ru.js'
import az from './locales/az.js'
import { read, write } from './lib/storage.js'

const dicts = { en, ru, az }

export const LANGS = [
  { code: 'en', label: 'EN', name: 'English' },
  { code: 'ru', label: 'RU', name: 'Русский' },
  { code: 'az', label: 'AZ', name: 'Azərbaycan' },
]

const get = (obj, path) => path.split('.').reduce((acc, k) => (acc == null ? acc : acc[k]), obj)

function detect() {
  const saved = read('outliers.lang')
  if (dicts[saved]) return saved
  const nav = (navigator.language || 'en').slice(0, 2).toLowerCase()
  return dicts[nav] ? nav : 'en'
}

const I18nContext = createContext(null)
export const useI18n = () => useContext(I18nContext)

export function I18nProvider({ children }) {
  const [lang, setLangState] = useState(detect)

  useEffect(() => {
    document.documentElement.lang = lang
  }, [lang])

  const setLang = useCallback((l) => {
    if (!dicts[l]) return
    setLangState(l)
    write('outliers.lang', l)
  }, [])

  const t = useCallback(
    (key, vars) => {
      let s = get(dicts[lang], key)
      if (typeof s !== 'string') s = get(dicts.en, key)
      if (typeof s !== 'string') return key
      if (vars) for (const [k, v] of Object.entries(vars)) s = s.split(`{${k}}`).join(String(v))
      return s
    },
    [lang],
  )

  const value = useMemo(() => ({ lang, setLang, t }), [lang, setLang, t])
  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>
}
