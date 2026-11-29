import { useLayoutEffect, useRef, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { Moon, Sun } from 'lucide-react'
import { LANGS, useI18n } from '../i18n.jsx'
import { useTheme } from '../theme.jsx'
import { useAuth } from '../auth.jsx'
import { api } from '../lib/api.js'
import { ease, spring } from '../lib/hooks.js'
import Modal from './Modal.jsx'

export function Avatar({ user, size = 40, className = '' }) {
  const initials = user ? `${user.firstName?.[0] || ''}${user.lastName?.[0] || ''}`.toUpperCase() : ''
  return (
    <span className={`avatar ${className}`} style={{ width: size, height: size, fontSize: Math.max(11, Math.round(size * 0.36)) }}>
      {user?.avatarUrl ? <img src={user.avatarUrl} alt="" loading="lazy" /> : <span>{initials}</span>}
    </span>
  )
}

export function Spinner({ size = 16 }) {
  return <span className="spinner" style={{ width: size, height: size }} aria-hidden="true" />
}

/** Form field. Use as="div" when the control is not a single input (a <label> would forward clicks). */
export function Field({ label, hint, children, as: Tag = 'label', className = '' }) {
  return (
    <Tag className={`field ${className}`}>
      {label && <span className="field-label">{label}</span>}
      {children}
      {hint && <span className="field-hint">{hint}</span>}
    </Tag>
  )
}

export function PageHead({ title, subtitle, actions }) {
  return (
    <div className="page-head">
      <div className="page-head-text">
        <h1>{title}</h1>
        {subtitle && <p>{subtitle}</p>}
      </div>
      {actions && <div className="page-actions">{actions}</div>}
    </div>
  )
}

export function Empty({ icon: Icon, title, hint, action, compact }) {
  return (
    <motion.div
      className={`empty ${compact ? 'compact' : ''}`}
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.4, ease }}
    >
      {Icon && (
        <div className="empty-icon">
          <span className="empty-ring" />
          <span className="empty-ring r2" />
          <Icon size={compact ? 20 : 24} strokeWidth={1.6} />
        </div>
      )}
      <h3>{title}</h3>
      {hint && <p>{hint}</p>}
      {action}
    </motion.div>
  )
}

export function Skeletons({ n = 3, height = 120 }) {
  return (
    <div className="stack">
      {Array.from({ length: n }, (_, i) => (
        <div key={i} className="skeleton" style={{ height, animationDelay: `${i * 0.12}s` }} />
      ))}
    </div>
  )
}

const coarse = () => window.matchMedia('(pointer: coarse)').matches

/** Grows with its content. onSubmit fires on Enter (desktop only; Shift+Enter = new line). */
export function AutoTextarea({ value, onChange, onSubmit, className = 'textarea', minRows = 1, maxHeight = 240, ...rest }) {
  const ref = useRef(null)
  useLayoutEffect(() => {
    const el = ref.current
    if (!el) return
    el.style.height = 'auto'
    el.style.height = `${Math.min(el.scrollHeight, maxHeight)}px`
  }, [value, maxHeight])
  return (
    <textarea
      ref={ref}
      rows={minRows}
      className={className}
      value={value}
      onChange={(e) => onChange(e.target.value)}
      onKeyDown={(e) => {
        if (onSubmit && e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing && !coarse()) {
          e.preventDefault()
          onSubmit()
        }
      }}
      {...rest}
    />
  )
}

/** Segmented control with a sliding glass thumb. `id` must be unique on the page. */
export function Segmented({ id, value, onChange, options, size }) {
  return (
    <div className={`seg ${size === 'sm' ? 'seg-sm' : ''}`} role="tablist">
      {options.map((o) => {
        const active = o.value === value
        return (
          <button
            key={o.value}
            type="button"
            role="tab"
            aria-selected={active}
            className={`seg-item ${active ? 'active' : ''}`}
            onClick={() => onChange(o.value)}
          >
            {active && <motion.span layoutId={`seg-${id}`} className="seg-thumb" transition={spring} />}
            <span className="seg-label">
              {o.icon}
              {o.label}
              {o.count > 0 && <span className="seg-count">{o.count}</span>}
            </span>
          </button>
        )
      })}
    </div>
  )
}

export function Confirm({ open, onClose, onConfirm, title, text, confirmLabel, danger = true }) {
  const { t } = useI18n()
  const [busy, setBusy] = useState(false)
  const run = async () => {
    setBusy(true)
    try {
      await onConfirm()
      onClose()
    } catch {
      /* caller reports errors */
    } finally {
      setBusy(false)
    }
  }
  return (
    <Modal
      open={open}
      onClose={onClose}
      title={title}
      size="sm"
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t('common.cancel')}
          </button>
          <button type="button" className={`btn ${danger ? 'btn-danger' : 'btn-primary'}`} onClick={run} disabled={busy}>
            {busy ? <Spinner /> : confirmLabel || t('common.delete')}
          </button>
        </>
      }
    >
      <p className="muted">{text || t('common.cannotUndo')}</p>
    </Modal>
  )
}

export function ThemeToggle({ className = '' }) {
  const { resolved, toggle } = useTheme()
  const { t } = useI18n()
  return (
    <button
      type="button"
      className={`btn btn-ghost btn-icon ${className}`}
      onClick={toggle}
      aria-label={t('nav.theme')}
      title={t('nav.theme')}
    >
      <AnimatePresence mode="wait" initial={false}>
        <motion.span
          key={resolved}
          className="icon-swap"
          initial={{ rotate: -90, scale: 0.5, opacity: 0 }}
          animate={{ rotate: 0, scale: 1, opacity: 1 }}
          exit={{ rotate: 90, scale: 0.5, opacity: 0 }}
          transition={{ duration: 0.2 }}
        >
          {resolved === 'dark' ? <Moon size={18} /> : <Sun size={18} />}
        </motion.span>
      </AnimatePresence>
    </button>
  )
}

export function LangSwitch({ id = 'lang' }) {
  const { lang, setLang } = useI18n()
  const { user, setUser } = useAuth()
  const change = (l) => {
    setLang(l)
    // Remember it on the account too, so emails arrive in the same language.
    if (user && user.language !== l) api('/me', { method: 'PUT', body: { language: l } }).then(setUser).catch(() => {})
  }
  return (
    <Segmented
      id={id}
      size="sm"
      value={lang}
      onChange={change}
      options={LANGS.map((l) => ({ value: l.code, label: l.label }))}
    />
  )
}

export function ProgressRing({ value = 0, size = 120, stroke = 10, label, className = '' }) {
  const r = (size - stroke) / 2
  const c = 2 * Math.PI * r
  const v = Math.max(0, Math.min(100, Math.round(value)))
  return (
    <div className={`ring ${className}`} style={{ width: size, height: size }} role="img" aria-label={`${v}%`}>
      <svg width={size} height={size} viewBox={`0 0 ${size} ${size}`}>
        <circle cx={size / 2} cy={size / 2} r={r} fill="none" strokeWidth={stroke} className="ring-track" />
        {v > 0 && (
          <motion.circle
            cx={size / 2}
            cy={size / 2}
            r={r}
            fill="none"
            strokeWidth={stroke}
            strokeLinecap="round"
            className="ring-value"
            strokeDasharray={c}
            initial={{ strokeDashoffset: c }}
            animate={{ strokeDashoffset: c * (1 - v / 100) }}
            transition={{ duration: 1.1, ease }}
          />
        )}
      </svg>
      <div className="ring-center">
        <strong style={{ fontSize: Math.max(12, Math.round(size * 0.22)) }}>
          {v}
          <small>%</small>
        </strong>
        {label && <span>{label}</span>}
      </div>
    </div>
  )
}
