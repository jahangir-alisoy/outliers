import { Lock, Sparkles } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { Avatar } from './ui.jsx'

const STATUS_TONE = { ACTIVE: 'chip-ok', UPCOMING: 'chip-warn', ENDED: '' }

export function StatusChip({ status }) {
  const { t } = useI18n()
  return <span className={`chip ${STATUS_TONE[status]}`}>{t(`events.status.${status}`)}</span>
}

export function AvatarStack({ users, total = users.length, size = 28 }) {
  const extra = total - users.length
  return (
    <span className="avatar-stack">
      {users.map((u) => (
        <Avatar key={u.id} user={u} size={size} />
      ))}
      {extra > 0 && <span className="stack-more">+{extra}</span>}
    </span>
  )
}

export function AiCoach() {
  const { t } = useI18n()
  return (
    <section className="ai-card glass" aria-disabled="true">
      <span className="ai-icon">
        <Sparkles size={20} strokeWidth={1.8} />
        <span className="ai-lock">
          <Lock size={10} strokeWidth={2.6} />
        </span>
      </span>
      <div className="ai-text">
        <strong>
          {t('events.ai.title')}
          <span className="soon">{t('events.ai.soon')}</span>
        </strong>
        <p>{t('events.ai.text')}</p>
      </div>
    </section>
  )
}
