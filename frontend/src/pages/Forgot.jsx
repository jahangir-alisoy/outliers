import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import { AlertCircle, ArrowRight, Eye, EyeOff } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { api, errorText } from '../lib/api.js'
import { ease } from '../lib/hooks.js'
import Background from '../components/Background.jsx'
import { Logo, LogoMark } from '../components/Logo.jsx'
import { useToast } from '../components/Toast.jsx'
import { Field, LangSwitch, OtpInput, PasswordStrength, Spinner, ThemeToggle } from '../components/ui.jsx'

export default function Forgot() {
  const { t } = useI18n()
  const auth = useAuth()
  const toast = useToast()
  const navigate = useNavigate()
  const location = useLocation()
  const [params] = useSearchParams()
  const linked = params.get('email') || ''
  const [email, setEmail] = useState(linked || location.state?.email || '')
  const [step, setStep] = useState(linked ? 'code' : 'email')
  const [code, setCode] = useState('')
  const [password, setPassword] = useState('')
  const [show, setShow] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [devHint, setDevHint] = useState(false)
  const [wait, setWait] = useState(0)

  useEffect(() => {
    if (wait <= 0) return
    const id = setTimeout(() => setWait((s) => s - 1), 1000)
    return () => clearTimeout(id)
  }, [wait])

  const send = async () => {
    setBusy(true)
    setError('')
    try {
      const r = await api('/auth/forgot', { method: 'POST', body: { email } })
      setDevHint(!r.emailed)
      setStep('code')
      setWait(60)
    } catch (ex) {
      setError(errorText(t, ex))
    } finally {
      setBusy(false)
    }
  }

  const reset = async () => {
    setBusy(true)
    setError('')
    try {
      await auth.resetPassword({ email, code, password })
      toast(t('forgot.done'))
      navigate('/app', { replace: true })
    } catch (ex) {
      setError(errorText(t, ex))
      setBusy(false)
    }
  }

  const submit = (e) => {
    e.preventDefault()
    if (step === 'email') send()
    else reset()
  }

  const codeStep = step === 'code'

  return (
    <div className="auth">
      <Background />
      <div className="auth-top">
        <Link to="/" className="side-brand">
          <Logo size={28} />
        </Link>
        <div className="row gap-6">
          <LangSwitch id="lang-forgot" />
          <ThemeToggle />
        </div>
      </div>

      <motion.form
        key={step}
        onSubmit={submit}
        className="auth-card glass"
        initial={{ opacity: 0, y: 18, scale: 0.98 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        transition={{ duration: 0.5, ease }}
      >
        <div className="auth-head">
          <LogoMark size={44} className="auth-logo" />
          <h1>{codeStep ? t('forgot.checkTitle') : t('forgot.title')}</h1>
          <p>{codeStep ? t('forgot.checkLead', { email }) : t('forgot.lead')}</p>
        </div>

        {codeStep ? (
          <>
            {devHint && <p className="notice">{t('verify.devHint')}</p>}
            <Field as="div" label={t('forgot.code')}>
              <OtpInput onChange={setCode} />
            </Field>
            <Field label={t('forgot.newPassword')}>
              <span className="input-wrap">
                <input
                  className="input"
                  type={show ? 'text' : 'password'}
                  required
                  minLength={6}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  autoComplete="new-password"
                />
                <button type="button" className="input-btn" onClick={() => setShow((s) => !s)} aria-label="Show password">
                  {show ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </span>
              <PasswordStrength value={password} />
            </Field>
          </>
        ) : (
          <Field label={t('auth.email')}>
            <input
              className="input"
              type="email"
              required
              autoFocus
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              autoComplete="email"
              inputMode="email"
            />
          </Field>
        )}

        <AnimatePresence>
          {error && (
            <motion.div className="form-error" initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: 'auto' }} exit={{ opacity: 0, height: 0 }}>
              <span>
                <AlertCircle size={16} />
                {error}
              </span>
            </motion.div>
          )}
        </AnimatePresence>

        <button type="submit" className="btn btn-primary btn-lg w-full" disabled={busy || (codeStep && (code.length < 6 || password.length < 6))}>
          {busy ? (
            <Spinner />
          ) : (
            <>
              {codeStep ? t('forgot.save') : t('forgot.send')}
              <ArrowRight size={18} />
            </>
          )}
        </button>

        {codeStep && (
          <div className="auth-links">
            <button type="button" className="btn btn-ghost btn-sm" onClick={send} disabled={busy || wait > 0}>
              {wait > 0 ? t('verify.resendIn', { s: wait }) : t('verify.resend')}
            </button>
            <button
              type="button"
              className="btn btn-ghost btn-sm"
              onClick={() => {
                setStep('email')
                setError('')
                setCode('')
              }}
            >
              {t('forgot.otherEmail')}
            </button>
          </div>
        )}

        <p className="auth-switch">
          <Link to="/login">{t('forgot.back')}</Link>
        </p>
      </motion.form>
    </div>
  )
}
