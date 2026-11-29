import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ArrowUpRight, Camera, Check, ImagePlus, KeyRound, LogOut, Mail, Monitor, Moon, ShieldCheck, Sun, Trash2 } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { useTheme } from '../theme.jsx'
import { api, errorText, upload } from '../lib/api.js'
import { socialHref } from '../lib/format.js'
import { useToast } from '../components/Toast.jsx'
import { Avatar, Field, LangSwitch, OtpInput, PageHead, PasswordStrength, Segmented, Spinner, VerifiedBadge } from '../components/ui.jsx'
import Modal from '../components/Modal.jsx'
import { SOCIALS } from './Profile.jsx'

export default function Settings() {
  const { user, setUser, logout } = useAuth()
  const { t } = useI18n()
  const { theme, setTheme } = useTheme()
  const toast = useToast()

  const [f, setF] = useState(() => ({
    firstName: user.firstName,
    lastName: user.lastName,
    headline: user.headline || '',
    bio: user.bio || '',
    location: user.location || '',
    ...Object.fromEntries(SOCIALS.map((s) => [s.key, user.socials?.[s.key] || ''])),
  }))
  const [saving, setSaving] = useState(false)
  const [uploading, setUploading] = useState(null)
  const [pw, setPw] = useState({ currentPassword: '', newPassword: '' })
  const [pwBusy, setPwBusy] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const avatarRef = useRef(null)
  const coverRef = useRef(null)

  const set = (k) => (e) => setF((s) => ({ ...s, [k]: e.target.value }))

  const save = async (e) => {
    e.preventDefault()
    setSaving(true)
    try {
      setUser(await api('/me', { method: 'PUT', body: f }))
      toast(t('common.saved'))
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setSaving(false)
    }
  }

  const onFile = (kind) => async (e) => {
    const file = e.target.files?.[0]
    e.target.value = ''
    if (!file) return
    setUploading(kind)
    try {
      setUser(await upload(`/me/${kind}`, file))
      toast(t('common.saved'))
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setUploading(null)
    }
  }

  const removeImage = async (kind) => {
    try {
      setUser(await api(`/me/${kind}`, { method: 'DELETE' }))
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    }
  }

  const pref = async (body) => {
    try {
      setUser(await api('/me', { method: 'PUT', body }))
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    }
  }

  const changePassword = async (e) => {
    e.preventDefault()
    setPwBusy(true)
    try {
      await api('/me/password', { method: 'PUT', body: pw })
      setPw({ currentPassword: '', newPassword: '' })
      toast(t('settings.passwordChanged'))
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setPwBusy(false)
    }
  }

  return (
    <>
      <PageHead title={t('settings.title')} subtitle={t('settings.subtitle')} />

      {!user.verified && <VerifyCard user={user} onVerified={setUser} />}

      <section className="card glass">
        <h3 className="card-title">{t('settings.photos')}</h3>
        <div className="photo-row">
          <div className="photo-avatar">
            <Avatar user={user} size={84} />
            <button type="button" className="photo-cam" onClick={() => avatarRef.current?.click()} aria-label={t('settings.avatar')}>
              {uploading === 'avatar' ? <Spinner size={14} /> : <Camera size={15} />}
            </button>
          </div>
          <div className="photo-text">
            <strong>{t('settings.avatar')}</strong>
            <span className="muted small">{t('settings.avatarHint')}</span>
            <div className="row gap-6 mt-8">
              <button type="button" className="btn btn-glass btn-sm" onClick={() => avatarRef.current?.click()}>
                {t('common.upload')}
              </button>
              {user.avatarUrl && (
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => removeImage('avatar')}>
                  <Trash2 size={14} />
                  {t('common.remove')}
                </button>
              )}
            </div>
          </div>
          <input ref={avatarRef} type="file" accept="image/png,image/jpeg,image/webp,image/gif" hidden onChange={onFile('avatar')} />
        </div>

        <div className="cover-edit">
          <div
            className={`cover cover-preview ${user.coverUrl ? 'has-image' : ''}`}
            style={user.coverUrl ? { backgroundImage: `url(${user.coverUrl})` } : undefined}
          >
            <button type="button" className="btn btn-glass btn-sm cover-btn" onClick={() => coverRef.current?.click()}>
              {uploading === 'cover' ? <Spinner size={14} /> : <ImagePlus size={15} />}
              {t('settings.cover')}
            </button>
            {user.coverUrl && (
              <button type="button" className="btn btn-glass btn-icon btn-sm cover-del" onClick={() => removeImage('cover')} aria-label={t('common.remove')}>
                <Trash2 size={14} />
              </button>
            )}
          </div>
          <span className="muted small">{t('settings.coverHint')}</span>
          <input ref={coverRef} type="file" accept="image/png,image/jpeg,image/webp,image/gif" hidden onChange={onFile('cover')} />
        </div>
      </section>

      <form className="card glass form" onSubmit={save}>
        <h3 className="card-title">{t('settings.personal')}</h3>
        <div className="grid-2">
          <Field label={t('auth.firstName')}>
            <input className="input" required maxLength={60} value={f.firstName} onChange={set('firstName')} autoComplete="given-name" />
          </Field>
          <Field label={t('auth.lastName')}>
            <input className="input" required maxLength={60} value={f.lastName} onChange={set('lastName')} autoComplete="family-name" />
          </Field>
        </div>
        <Field label={t('settings.headline')}>
          <input className="input" maxLength={120} value={f.headline} onChange={set('headline')} placeholder={t('settings.headlinePh')} />
        </Field>
        <Field label={t('settings.location')}>
          <input className="input" maxLength={80} value={f.location} onChange={set('location')} placeholder={t('settings.locationPh')} />
        </Field>
        <Field label={t('settings.bio')}>
          <textarea className="textarea" rows={4} maxLength={2000} value={f.bio} onChange={set('bio')} placeholder={t('settings.bioPh')} />
        </Field>

        <h3 className="card-title mt-8">{t('settings.socials')}</h3>
        <p className="muted small mt-n8">{t('settings.socialsHint')}</p>
        <div className="grid-2">
          {SOCIALS.map((s) => {
            const href = socialHref(s.key, f[s.key])
            return (
              <div key={s.key} className="social-field">
                <label className="input-icon">
                  <s.icon size={16} />
                  <input
                    className="input"
                    maxLength={200}
                    value={f[s.key]}
                    onChange={set(s.key)}
                    placeholder={s.key === 'website' ? 'example.com' : `${s.label} · username`}
                    aria-label={s.label}
                  />
                </label>
                {href && (
                  <a className="social-preview" href={href} target="_blank" rel="noopener noreferrer">
                    <span className="truncate">{href.replace(/^https?:\/\/(www\.)?/i, '')}</span>
                    <ArrowUpRight size={12} />
                  </a>
                )}
              </div>
            )
          })}
        </div>

        <div className="form-actions">
          <button type="submit" className="btn btn-primary" disabled={saving}>
            {saving ? <Spinner /> : t('common.save')}
          </button>
        </div>
      </form>

      <section className="card glass">
        <h3 className="card-title">{t('settings.preferences')}</h3>
        <div className="pref">
          <span>{t('settings.language')}</span>
          <LangSwitch id="lang-settings" />
        </div>
        <div className="pref">
          <span>{t('settings.theme')}</span>
          <Segmented
            id="theme-settings"
            size="sm"
            iconOnly
            value={theme}
            onChange={setTheme}
            options={[
              { value: 'light', label: <Sun size={15} />, title: t('theme.light') },
              { value: 'dark', label: <Moon size={15} />, title: t('theme.dark') },
              { value: 'system', label: <Monitor size={15} />, title: t('theme.system') },
            ]}
          />
        </div>
        <div className="pref">
          <span className="pref-text">
            {t('settings.reminders')}
            <span className="muted small">{t('settings.remindersHint')}</span>
          </span>
          <button
            type="button"
            role="switch"
            aria-checked={user.emailReminders}
            className={`switch ${user.emailReminders ? 'on' : ''}`}
            onClick={() => pref({ emailReminders: !user.emailReminders })}
          >
            <span />
          </button>
        </div>
      </section>

      <form className="card glass form" onSubmit={changePassword}>
        <h3 className="card-title">
          <KeyRound size={17} />
          {t('settings.security')}
        </h3>
        <div className="grid-2">
          <Field label={t('settings.currentPassword')}>
            <input
              className="input"
              type="password"
              required
              autoComplete="current-password"
              value={pw.currentPassword}
              onChange={(e) => setPw((s) => ({ ...s, currentPassword: e.target.value }))}
            />
          </Field>
          <Field label={t('settings.newPassword')}>
            <input
              className="input"
              type="password"
              required
              minLength={6}
              autoComplete="new-password"
              value={pw.newPassword}
              onChange={(e) => setPw((s) => ({ ...s, newPassword: e.target.value }))}
            />
            <PasswordStrength value={pw.newPassword} />
          </Field>
        </div>
        <div className="form-actions">
          <button type="submit" className="btn btn-glass" disabled={pwBusy}>
            {pwBusy ? <Spinner /> : t('settings.changePassword')}
          </button>
        </div>
      </form>

      <section className="card glass">
        <h3 className="card-title">{t('settings.account')}</h3>
        <div className="pref">
          <span className="pref-text">
            {t('settings.email')}
            <span className="muted small row gap-4">
              {user.email}
              {user.verified && <VerifiedBadge />}
            </span>
          </span>
          <button type="button" className="btn btn-glass btn-sm btn-danger-text" onClick={logout}>
            <LogOut size={15} />
            {t('settings.logout')}
          </button>
        </div>
        <div className="pref">
          <span className="pref-text">
            {t('settings.deleteAccount')}
            <span className="muted small">{t('settings.deleteHint')}</span>
          </span>
          <button type="button" className="btn btn-sm btn-danger-soft" onClick={() => setDeleting(true)}>
            <Trash2 size={15} />
            {t('settings.deleteAccount')}
          </button>
        </div>
      </section>

      <DeleteAccountModal open={deleting} onClose={() => setDeleting(false)} />
    </>
  )
}

/** Email verification: send a one-time code, then type it in. */
function VerifyCard({ user, onVerified }) {
  const { t } = useI18n()
  const toast = useToast()
  const [sent, setSent] = useState(null)
  const [code, setCode] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [busy, setBusy] = useState(false)
  const [now, setNow] = useState(Date.now())

  useEffect(() => {
    if (!sent) return
    const id = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(id)
  }, [sent])

  const wait = sent ? Math.max(0, 60 - Math.floor((now - new Date(sent.sentAt).getTime()) / 1000)) : 0

  const send = async () => {
    setBusy(true)
    try {
      setSent(await api('/me/verification', { method: 'POST' }))
      setNow(Date.now())
      setCode('')
      setAttempt((n) => n + 1)
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setBusy(false)
    }
  }

  const confirm = async (value = code) => {
    if (value.length !== 6) return
    setBusy(true)
    try {
      onVerified(await api('/me/verification/confirm', { method: 'POST', body: { code: value } }))
      toast(t('verify.done'))
    } catch (ex) {
      toast(errorText(t, ex), 'error')
      setCode('')
      setAttempt((n) => n + 1)
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="card glass verify-card">
      <div className="verify-head">
        <span className="verify-icon">
          <ShieldCheck size={20} />
        </span>
        <div>
          <h3 className="card-title">{t('verify.title')}</h3>
          <p className="muted small">{sent ? t('verify.sentTo', { email: user.email }) : t('verify.lead', { email: user.email })}</p>
        </div>
      </div>
      {!sent ? (
        <button type="button" className="btn btn-primary" onClick={send} disabled={busy}>
          {busy ? <Spinner /> : <Mail size={16} />}
          {t('verify.send')}
        </button>
      ) : (
        <div className="verify-step">
          {!sent.emailed && <p className="notice small">{t('verify.devHint')}</p>}
          <OtpInput key={attempt} onChange={setCode} onComplete={confirm} disabled={busy} />
          <div className="row gap-8 wrap">
            <button type="button" className="btn btn-primary" onClick={() => confirm()} disabled={busy || code.length !== 6}>
              {busy ? <Spinner /> : <Check size={16} />}
              {t('verify.confirm')}
            </button>
            <button type="button" className="btn btn-ghost" onClick={send} disabled={busy || wait > 0}>
              {wait > 0 ? t('verify.resendIn', { s: wait }) : t('verify.resend')}
            </button>
          </div>
        </div>
      )}
    </section>
  )
}

/** Permanently delete the account after confirming with the password. */
function DeleteAccountModal({ open, onClose }) {
  const { t } = useI18n()
  const toast = useToast()
  const { logout } = useAuth()
  const navigate = useNavigate()
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (open) setPassword('')
  }, [open])

  const run = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      await api('/me/delete', { method: 'POST', body: { password } })
      onClose()
      navigate('/', { replace: true })
      logout()
      toast(t('settings.deleted'))
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={t('settings.deleteTitle')}
      size="sm"
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t('common.cancel')}
          </button>
          <button type="submit" form="delete-account-form" className="btn btn-danger" disabled={busy || !password}>
            {busy ? <Spinner /> : t('settings.deleteConfirm')}
          </button>
        </>
      }
    >
      <form id="delete-account-form" className="form" onSubmit={run}>
        <p className="muted">{t('settings.deleteText')}</p>
        <Field label={t('settings.passwordToConfirm')}>
          <input className="input" type="password" required autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} />
        </Field>
      </form>
    </Modal>
  )
}
