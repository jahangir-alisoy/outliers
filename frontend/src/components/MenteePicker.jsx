import { Check, Layers, Users } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { fullName } from '../lib/format.js'
import { Avatar } from './ui.jsx'

export default function MenteePicker({ mentees, groups = [], selected, onChange }) {
  const { t } = useI18n()
  const known = new Set(mentees.map((m) => m.id))
  const covers = (ids) => ids.length > 0 && ids.every((id) => selected.includes(id))
  const toggleMany = (ids) => onChange(covers(ids) ? selected.filter((id) => !ids.includes(id)) : [...new Set([...selected, ...ids])])
  const toggle = (id) => onChange(selected.includes(id) ? selected.filter((x) => x !== id) : [...selected, id])

  const bulk = [
    ...(mentees.length > 1 ? [{ key: 'all', icon: Users, title: t('tasks.allMentees'), ids: mentees.map((m) => m.id) }] : []),
    ...groups
      .map((g) => ({ key: `g${g.id}`, icon: Layers, title: g.name, ids: g.members.map((m) => m.id).filter((id) => known.has(id)) }))
      .filter((g) => g.ids.length > 0),
  ]

  return (
    <div className="pick-list assignees">
      {bulk.map((b) => {
        const on = covers(b.ids)
        const Icon = b.icon
        return (
          <button type="button" key={b.key} className={`pick ${on ? 'on' : ''}`} onClick={() => toggleMany(b.ids)}>
            <span className="pick-all-icon">
              <Icon size={16} />
            </span>
            <span className="pick-text">
              <strong>{b.title}</strong>
              <span>{t('tasks.menteesCount', { n: b.ids.length })}</span>
            </span>
            <span className="check">{on && <Check size={13} strokeWidth={3} />}</span>
          </button>
        )
      })}
      {mentees.map((m) => {
        const on = selected.includes(m.id)
        return (
          <button type="button" key={m.id} className={`pick ${on ? 'on' : ''}`} onClick={() => toggle(m.id)}>
            <Avatar user={m} size={32} />
            <span className="pick-text">
              <strong>{fullName(m)}</strong>
              {m.headline && <span>{m.headline}</span>}
            </span>
            <span className="check">{on && <Check size={13} strokeWidth={3} />}</span>
          </button>
        )
      })}
    </div>
  )
}
