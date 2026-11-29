import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { api, setUnauthorizedHandler, token } from './lib/api.js'
import { read } from './lib/storage.js'
import { useI18n } from './i18n.jsx'

const AuthContext = createContext(null)
export const useAuth = () => useContext(AuthContext)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [ready, setReady] = useState(false)
  const { setLang } = useI18n()

  const logout = useCallback(() => {
    token.set(null)
    setUser(null)
  }, [])

  useEffect(() => setUnauthorizedHandler(logout), [logout])

  useEffect(() => {
    if (!token.get()) {
      setReady(true)
      return
    }
    api('/me')
      .then(setUser)
      .catch(() => token.set(null))
      .finally(() => setReady(true))
  }, [])

  const finish = useCallback(
    (res) => {
      token.set(res.token)
      setUser(res.user)
      if (!read('outliers.lang') && res.user.language) setLang(res.user.language)
      return res.user
    },
    [setLang],
  )

  const login = useCallback(
    async (email, password) => finish(await api('/auth/login', { method: 'POST', body: { email, password } })),
    [finish],
  )
  const register = useCallback(
    async (body) => finish(await api('/auth/register', { method: 'POST', body })),
    [finish],
  )
  const resetPassword = useCallback(
    async (body) => finish(await api('/auth/reset', { method: 'POST', body })),
    [finish],
  )

  const value = useMemo(
    () => ({ user, ready, setUser, login, register, resetPassword, logout }),
    [user, ready, login, register, resetPassword, logout],
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
