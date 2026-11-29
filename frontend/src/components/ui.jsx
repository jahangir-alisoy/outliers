import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { BadgeCheck, File, FileArchive, FileImage, FileText, FileVideo, Moon, MoreHorizontal, Sun } from 'lucide-react'
import { LANGS, useI18n } from '../i18n.jsx'
import { useTheme } from '../theme.jsx'
import { useAuth } from '../auth.jsx'
import { api, fileUrl } from '../lib/api.js'
import { ease } from '../lib/hooks.js'
import { useLiquid } from '../lib/liquid.js'
import { fullName } from '../lib/format.js'
import Modal from './Modal.jsx'

export function Avatar({ user, size = 40, className = '' }) {
  const initials = user ? `${user.firstName?.[0] || ''}${user.lastName?.[0] || ''}`.toUpperCase() : ''
  return (
    <span className={`avatar ${className}`} style={{ width: size, height: size, fontSize: Math.max(11, Math.round(size * 0.36)) }}>
      {user?.avatarUrl ? <img src={fileUrl(user.avatarUrl)} alt="" loading="lazy" decoding="async" /> : <span>{initials}</span>}
    </span>
  )
}

export function VerifiedBadge({ size = '1.05em' }) {
  const { t } = useI18n()
  return (
    <span className="verified" title={t('verify.badge')} aria-label={t('verify.badge')} role="img">
      <BadgeCheck size={size} />
    </span>
  )
}

export function UserName({ user, as: Tag = 'strong', className = '' }) {
  return (
    <Tag className={`user-name ${className}`}>
      <span className="truncate">{fullName(user)}</span>
      {user?.verified && <VerifiedBadge />}
    </Tag>
  )
}

export function OtpInput({ length = 6, onChange, onComplete, disabled }) {
  const [digits, setDigits] = useState(() => Array(length).fill(''))
  const refs = useRef([])

  useEffect(() => {
    refs.current[0]?.focus()
  }, [])

  const commit = (next, focus) => {
    setDigits(next)
    const value = next.join('')
    onChange?.(value)
    if (focus != null) refs.current[Math.min(focus, length - 1)]?.focus()
    if (next.every(Boolean)) onComplete?.(value)
  }

  const onInput = (i, raw) => {
    const typed = raw.replace(/\D/g, '')
    const next = [...digits]
    if (!typed) {
      next[i] = ''
      commit(next)
      return
    }
    typed.split('').forEach((d, k) => {
      if (i + k < length) next[i + k] = d
    })
    commit(next, i + typed.length)
  }

  const onKeyDown = (i, e) => {
    if (e.key === 'Backspace' && !digits[i] && i > 0) {
      e.preventDefault()
      const next = [...digits]
      next[i - 1] = ''
      commit(next, i - 1)
    } else if (e.key === 'ArrowLeft' && i > 0) refs.current[i - 1]?.focus()
    else if (e.key === 'ArrowRight' && i < length - 1) refs.current[i + 1]?.focus()
  }

  const onPaste = (e) => {
    const pasted = e.clipboardData.getData('text').replace(/\D/g, '').slice(0, length)
    if (!pasted) return
    e.preventDefault()
    commit(Array.from({ length }, (_, k) => pasted[k] || ''), pasted.length)
  }

  return (
    <div className="otp" onPaste={onPaste}>
      {digits.map((d, i) => (
        <input
          key={i}
          ref={(el) => (refs.current[i] = el)}
          className="otp-box"
          value={d}
          inputMode="numeric"
          autoComplete={i === 0 ? 'one-time-code' : 'off'}
          maxLength={length}
          disabled={disabled}
          aria-label={`${i + 1}`}
          onChange={(e) => onInput(i, e.target.value)}
          onKeyDown={(e) => onKeyDown(i, e)}
          onFocus={(e) => e.target.select()}
        />
      ))}
    </div>
  )
}

export function passwordScore(pw) {
  let score = 0
  if (pw.length >= 8) score++
  if (pw.length >= 12) score++
  if (/[a-z]/.test(pw) && /[A-Z]/.test(pw)) score++
  if (/\d/.test(pw)) score++
  if (/[^A-Za-z0-9]/.test(pw)) score++
  if (/^(.)\1+$/.test(pw) || /^(123456|password|qwerty|111111|abc123|654321)/i.test(pw)) score = 0
  return Math.max(1, Math.min(4, score))
}

const PW_LEVELS = ['weak', 'weak', 'fair', 'good', 'strong']

export function PasswordStrength({ value }) {
  const { t } = useI18n()
  if (!value) return null
  const short = value.length < 6
  const score = short ? 1 : passwordScore(value)
  const level = short ? 'short' : PW_LEVELS[score]
  return (
    <div className={`pw-meter pw-${level}`} aria-live="polite">
      <div className="pw-bars">
        {[1, 2, 3, 4].map((i) => (
          <span key={i} className={i <= score ? 'on' : ''} />
        ))}
      </div>
      <span className="pw-label">{t(`password.${level}`)}</span>
    </div>
  )
}

export function Spinner({ size = 16 }) {
  return <span className="spinner" style={{ width: size, height: size }} aria-hidden="true" />
}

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

export function Segmented({ value, onChange, options, size, iconOnly }) {
  const active = options.findIndex((o) => o.value === value)
  const { ref, lensRef, hover, handlers } = useLiquid({ count: options.length, active, onSelect: (i) => onChange(options[i].value) })
  const shown = hover ?? active
  return (
    <div ref={ref} className={`seg ${size === 'sm' ? 'seg-sm' : ''} ${iconOnly ? 'seg-icons' : ''}`} role="tablist" {...handlers}>
      <span ref={lensRef} className="lens seg-lens" style={{ opacity: shown < 0 ? 0 : 1 }} aria-hidden="true">
        <span className="lens-body" />
      </span>
      {options.map((o, i) => (
        <button
          key={o.value}
          type="button"
          role="tab"
          data-liquid
          aria-selected={o.value === value}
          aria-label={o.title}
          title={o.title}
          className={`seg-item ${shown === i ? 'active' : ''} ${hover === i ? 'lensed' : ''}`}
          onClick={(e) => {
            if (e.detail === 0) onChange(o.value)
          }}
        >
          <span className="seg-label">
            {o.icon}
            {o.label}
            {o.count > 0 && <span className="seg-count">{o.count}</span>}
          </span>
        </button>
      ))}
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

export function LangSwitch() {
  const { lang, setLang } = useI18n()
  const { user, setUser } = useAuth()
  const change = (l) => {
    setLang(l)
    if (user && user.language !== l) api('/me', { method: 'PUT', body: { language: l } }).then(setUser).catch(() => {})
  }
  return (
    <Segmented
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

export function FileIcon({ name, size = 16 }) {
  const ext = name.split('.').pop().toLowerCase()
  if (['png', 'jpg', 'jpeg', 'webp', 'gif'].includes(ext)) return <FileImage size={size} />
  if (['mp4', 'webm', 'mov', 'm4v'].includes(ext)) return <FileVideo size={size} />
  if (ext === 'zip') return <FileArchive size={size} />
  if (['pdf', 'doc', 'docx', 'odt', 'rtf', 'txt', 'md'].includes(ext)) return <FileText size={size} />
  return <File size={size} />
}

export function MoreMenu({ items, label, onOpenChange }) {
  const [open, setOpen] = useState(false)
  const ref = useRef(null)

  const toggle = (value) => {
    setOpen(value)
    onOpenChange?.(value)
  }

  useEffect(() => {
    if (!open) return
    const outside = (e) => {
      if (!ref.current?.contains(e.target)) toggle(false)
    }
    const key = (e) => e.key === 'Escape' && toggle(false)
    document.addEventListener('pointerdown', outside)
    document.addEventListener('keydown', key)
    return () => {
      document.removeEventListener('pointerdown', outside)
      document.removeEventListener('keydown', key)
    }
  }, [open])

  return (
    <div className="more" ref={ref}>
      <button type="button" className="btn btn-ghost btn-icon btn-sm" onClick={() => toggle(!open)} aria-label={label} title={label} aria-expanded={open}>
        <MoreHorizontal size={18} />
      </button>
      <AnimatePresence>
        {open && (
          <motion.div
            className="more-menu glass"
            role="menu"
            initial={{ opacity: 0, scale: 0.95, y: -4 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.95, y: -4 }}
            transition={{ duration: 0.14 }}
          >
            {items.map(({ icon: Icon, label: text, danger, onClick }) => (
              <button
                key={text}
                type="button"
                role="menuitem"
                className={`menu-item ${danger ? 'danger' : ''}`}
                onClick={() => {
                  toggle(false)
                  onClick()
                }}
              >
                <Icon size={16} />
                {text}
              </button>
            ))}
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  )
}
