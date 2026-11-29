import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import { AlertCircle, ArrowRight, Compass, Eye, EyeOff, GraduationCap } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { errorText } from '../lib/api.js'
import { ease, spring } from '../lib/hooks.js'
import Background from '../components/Background.jsx'
import { Logo, LogoMark } from '../components/Logo.jsx'
import { Field, LangSwitch, PasswordStrength, Spinner, ThemeToggle } from '../components/ui.jsx'

export default function Auth({ mode }) {
  const register = mode === 'register'
  const { t, lang } = useI18n()
  const auth = useAuth()
  const navigate = useNavigate()
  const [f, setF] = useState({ email: '', password: '', firstName: '', lastName: '', role: 'MENTEE' })
  const [show, setShow] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const set = (k) => (e) => setF((s) => ({ ...s, [k]: e.target.value }))

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError('')
    try {
      if (register) await auth.register({ ...f, language: lang })
      else await auth.login(f.email, f.password)
      navigate('/app', { replace: true })
    } catch (ex) {
      setError(errorText(t, ex))
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="auth">
      <Background />
      <div className="auth-top">
        <Link to="/" className="side-brand">
          <Logo size={28} />
        </Link>
        <div className="row gap-6">
          <LangSwitch id="lang-auth" />
          <ThemeToggle />
        </div>
      </div>

      <motion.form
        key={mode}
        onSubmit={submit}
        className="auth-card glass"
        initial={{ opacity: 0, y: 18, scale: 0.98 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        transition={{ duration: 0.5, ease }}
      >
        <div className="auth-head">
          <LogoMark size={44} className="auth-logo" />
          <h1>{register ? t('auth.createAccount') : t('auth.welcomeBack')}</h1>
          <p>{register ? t('auth.registerLead') : t('auth.loginLead')}</p>
        </div>

        {register && (
          <>
            <div className="role-pick" role="radiogroup">
              {[
                { value: 'MENTEE', icon: GraduationCap, hint: t('auth.menteeHint') },
                { value: 'MENTOR', icon: Compass, hint: t('auth.mentorHint') },
              ].map((r) => {
                const active = f.role === r.value
                return (
                  <button
                    type="button"
                    role="radio"
                    aria-checked={active}
                    key={r.value}
                    className={`role-opt ${active ? 'active' : ''}`}
                    onClick={() => setF((s) => ({ ...s, role: r.value }))}
                  >
                    {active && <motion.span layoutId="role-thumb" className="role-thumb" transition={spring} />}
                    <span className="role-ic">
                      <r.icon size={20} strokeWidth={1.8} />
                    </span>
                    <strong>{t(`roles.${r.value}`)}</strong>
                    <small>{r.hint}</small>
                  </button>
                )
              })}
            </div>
            <div className="grid-2">
              <Field label={t('auth.firstName')}>
                <input className="input" required maxLength={60} value={f.firstName} onChange={set('firstName')} autoComplete="given-name" />
              </Field>
              <Field label={t('auth.lastName')}>
                <input className="input" required maxLength={60} value={f.lastName} onChange={set('lastName')} autoComplete="family-name" />
              </Field>
            </div>
          </>
        )}

        <Field label={t('auth.email')}>
          <input className="input" type="email" required value={f.email} onChange={set('email')} autoComplete="email" inputMode="email" />
        </Field>
        <Field label={t('auth.password')}>
          <span className="input-wrap">
            <input
              className="input"
              type={show ? 'text' : 'password'}
              required
              minLength={register ? 6 : undefined}
              value={f.password}
              onChange={set('password')}
              autoComplete={register ? 'new-password' : 'current-password'}
            />
            <button type="button" className="input-btn" onClick={() => setShow((s) => !s)} aria-label="Show password">
              {show ? <EyeOff size={18} /> : <Eye size={18} />}
            </button>
          </span>
          {register && <PasswordStrength value={f.password} />}
        </Field>
        {!register && (
          <Link to="/forgot" state={{ email: f.email }} className="auth-forgot">
            {t('forgot.link')}
          </Link>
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

        <button type="submit" className="btn btn-primary btn-lg w-full" disabled={busy}>
          {busy ? (
            <Spinner />
          ) : (
            <>
              {register ? t('auth.registerCta') : t('auth.loginCta')}
              <ArrowRight size={18} />
            </>
          )}
        </button>

        <p className="auth-switch">
          {register ? t('auth.haveAccount') : t('auth.noAccount')}{' '}
          <Link to={register ? '/login' : '/register'}>{register ? t('auth.login') : t('auth.register')}</Link>
        </p>
      </motion.form>
    </div>
  )
}
