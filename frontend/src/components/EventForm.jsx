import { useEffect, useMemo, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { LayoutTemplate, Lock, Plus, Repeat, Target, WandSparkles, X } from 'lucide-react'
import { useAuth } from '../auth.jsx'
import { useI18n } from '../i18n.jsx'
import { api, errorText } from '../lib/api.js'
import { addDays, isoToday, linkedInTemplate } from '../lib/events.js'
import { ACHIEVEMENT_ICONS } from '../lib/icons.js'
import MenteePicker from './MenteePicker.jsx'
import Modal from './Modal.jsx'
import { useToast } from './Toast.jsx'
import { Field, Segmented, Spinner } from './ui.jsx'

const XP_OPTIONS = [5, 10, 15, 20, 25, 30, 40, 50, 75, 100]
const MAX_STEPS = 30
const DEFAULT_DAYS = 14

let counter = 0
const draft = (step = {}, key) => ({
  key: key || (step.id ? `id-${step.id}` : `step-${(counter += 1)}`),
  id: step.id,
  title: step.title || '',
  description: step.description || '',
  kind: step.kind || 'ONCE',
  xp: step.xp || 10,
})

function initial(event) {
  if (event) {
    return {
      title: event.title,
      description: event.description || '',
      icon: event.icon,
      startDate: event.startDate,
      endDate: event.endDate || '',
      participantIds: event.leaderboard.map((e) => e.user.id).filter((id) => id !== event.owner.id),
      steps: event.steps.map(draft),
      dailyReminder: event.dailyReminder,
      awardAchievement: event.awardAchievement,
      openToJoin: event.openToJoin,
    }
  }
  const start = isoToday()
  return {
    title: '',
    description: '',
    icon: 'target',
    startDate: start,
    endDate: addDays(start, DEFAULT_DAYS),
    participantIds: [],
    steps: [draft({}, 'first')],
    dailyReminder: true,
    awardAchievement: true,
    openToJoin: true,
  }
}

export default function EventForm({ open, event, onClose, onSaved }) {
  const { user } = useAuth()
  const { t } = useI18n()
  const toast = useToast()
  const [f, setF] = useState(() => initial(event))
  const [people, setPeople] = useState([])
  const [groups, setGroups] = useState([])
  const [busy, setBusy] = useState(false)
  const mentor = user.role === 'MENTOR'
  const ownerId = event ? event.owner.id : user.id
  const ownerIsMentor = event ? event.owner.role === 'MENTOR' : mentor

  useEffect(() => {
    if (!open) return
    setF(initial(event))
    api('/connections')
      .then((c) => setPeople(c.active.map((x) => x.user).filter((u) => u.role === 'MENTEE')))
      .catch(() => setPeople([]))
    if (mentor) {
      api('/groups')
        .then(setGroups)
        .catch(() => setGroups([]))
    }
  }, [open, event, mentor])

  const pickable = useMemo(() => {
    const all = new Map(people.map((p) => [p.id, p]))
    for (const entry of event?.leaderboard || []) {
      if (!all.has(entry.user.id)) all.set(entry.user.id, entry.user)
    }
    all.delete(ownerId)
    return [...all.values()]
  }, [people, event, ownerId])

  const set = (key) => (e) => setF((s) => ({ ...s, [key]: e.target.value }))
  const setValue = (key, value) => setF((s) => ({ ...s, [key]: value }))
  const setStep = (key, patch) => setF((s) => ({ ...s, steps: s.steps.map((x) => (x.key === key ? { ...x, ...patch } : x)) }))
  const addStep = () => setF((s) => ({ ...s, steps: [...s.steps, draft()].slice(0, MAX_STEPS) }))
  const removeStep = (key) => setF((s) => ({ ...s, steps: s.steps.filter((x) => x.key !== key) }))

  const applyTemplate = () => {
    const tpl = linkedInTemplate(t)
    setF((s) => ({
      ...s,
      title: s.title.trim() ? s.title : tpl.title,
      description: s.description.trim() ? s.description : tpl.description,
      icon: tpl.icon,
      steps: tpl.steps.map(draft),
    }))
  }

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    const body = {
      title: f.title,
      description: f.description,
      icon: f.icon,
      startDate: f.startDate,
      endDate: f.endDate || null,
      participantIds: f.participantIds,
      steps: f.steps
        .filter((s) => s.title.trim())
        .map(({ id, title, description, kind, xp }) => ({ id, title, description, kind, xp })),
      dailyReminder: f.dailyReminder,
      awardAchievement: f.awardAchievement,
      openToJoin: f.openToJoin,
    }
    try {
      const saved = await api(event ? `/events/${event.id}` : '/events', { method: event ? 'PUT' : 'POST', body })
      toast(event ? t('events.saved') : t('events.created'))
      onSaved(saved)
      onClose()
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
      title={event ? t('events.edit') : t('events.new')}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t('common.cancel')}
          </button>
          <button type="submit" form="event-form" className="btn btn-primary" disabled={busy}>
            {busy ? <Spinner /> : event ? t('common.save') : t('events.create')}
          </button>
        </>
      }
    >
      <form id="event-form" className="form" onSubmit={submit}>
        {!event && (
          <div className="form-tools">
            <button type="button" className="btn btn-glass btn-sm" onClick={applyTemplate}>
              <LayoutTemplate size={15} />
              {t('events.template')}
            </button>
            <button type="button" className="btn btn-glass btn-sm btn-locked" disabled title={t('events.ai.soon')}>
              <WandSparkles size={15} />
              {t('events.ai.generate')}
              <Lock size={13} />
            </button>
          </div>
        )}
        <Field as="div" label={t('events.icon')}>
          <div className="icon-grid">
            {Object.entries(ACHIEVEMENT_ICONS).map(([key, Icon]) => (
              <button type="button" key={key} className={`icon-opt ${f.icon === key ? 'on' : ''}`} onClick={() => setValue('icon', key)} aria-label={key} aria-pressed={f.icon === key}>
                <Icon size={20} strokeWidth={1.8} />
              </button>
            ))}
          </div>
        </Field>
        <Field label={t('events.name')}>
          <input className="input" required maxLength={120} value={f.title} onChange={set('title')} placeholder={t('events.namePh')} />
        </Field>
        <Field label={t('events.description')}>
          <textarea className="textarea" rows={3} maxLength={2000} value={f.description} onChange={set('description')} placeholder={t('events.descriptionPh')} />
        </Field>
        <div className="grid-2">
          <Field label={t('events.start')}>
            <input type="date" className="input" required value={f.startDate} onChange={set('startDate')} />
          </Field>
          <Field label={t('events.end')} hint={t('events.endHint')}>
            <input type="date" className="input" min={f.startDate} value={f.endDate} onChange={set('endDate')} />
          </Field>
        </div>
        <Field as="div" label={mentor ? t('events.who') : t('events.whoPeers')}>
          {pickable.length > 0 ? (
            <MenteePicker mentees={pickable} groups={groups} selected={f.participantIds} onChange={(ids) => setValue('participantIds', ids)} />
          ) : (
            <p className="muted small">{mentor ? t('events.noMentees') : t('events.noPeers')}</p>
          )}
        </Field>
        <Field as="div" label={t('events.steps')} hint={t('events.stepsHint')}>
          <div className="step-editor">
            <AnimatePresence initial={false}>
              {f.steps.map((s, i) => (
                <motion.div
                  key={s.key}
                  className="step-edit"
                  initial={{ opacity: 0, y: 6 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, scale: 0.97 }}
                  transition={{ duration: 0.2 }}
                >
                  <div className="step-edit-row">
                    <span className="step-index">{i + 1}</span>
                    <input className="input input-sm" maxLength={160} value={s.title} onChange={(e) => setStep(s.key, { title: e.target.value })} placeholder={t('events.stepPh')} />
                    <button type="button" className="btn btn-ghost btn-icon btn-sm" onClick={() => removeStep(s.key)} aria-label={t('events.removeStep')} title={t('events.removeStep')}>
                      <X size={16} />
                    </button>
                  </div>
                  <input className="input input-sm" maxLength={1000} value={s.description} onChange={(e) => setStep(s.key, { description: e.target.value })} placeholder={t('events.detailsPh')} />
                  <div className="step-edit-row">
                    <Segmented
                      id={s.key}
                      size="sm"
                      value={s.kind}
                      onChange={(kind) => setStep(s.key, { kind })}
                      options={[
                        { value: 'ONCE', label: t('events.once'), icon: <Target size={13} /> },
                        { value: 'DAILY', label: t('events.daily'), icon: <Repeat size={13} /> },
                      ]}
                    />
                    <select className="select select-sm" value={s.xp} onChange={(e) => setStep(s.key, { xp: Number(e.target.value) })} aria-label="XP">
                      {[...new Set([...XP_OPTIONS, s.xp])]
                        .sort((a, b) => a - b)
                        .map((x) => (
                          <option key={x} value={x}>
                            +{x} XP
                          </option>
                        ))}
                    </select>
                  </div>
                </motion.div>
              ))}
            </AnimatePresence>
            {f.steps.length < MAX_STEPS && (
              <button type="button" className="btn btn-glass btn-sm add-step" onClick={addStep}>
                <Plus size={15} />
                {t('events.addStep')}
              </button>
            )}
          </div>
        </Field>
        <div>
          <Toggle
            label={t('events.open')}
            hint={ownerIsMentor ? t('events.openHintMentor') : t('events.openHintMentee')}
            on={f.openToJoin}
            onChange={(v) => setValue('openToJoin', v)}
          />
          <Toggle label={t('events.reminder')} hint={t('events.reminderHint')} on={f.dailyReminder} onChange={(v) => setValue('dailyReminder', v)} />
          {ownerIsMentor && (
            <Toggle label={t('events.award')} hint={t('events.awardHint')} on={f.awardAchievement} onChange={(v) => setValue('awardAchievement', v)} />
          )}
        </div>
      </form>
    </Modal>
  )
}

function Toggle({ label, hint, on, onChange }) {
  return (
    <div className="pref">
      <span className="pref-text">
        {label}
        <span className="muted small">{hint}</span>
      </span>
      <button type="button" role="switch" aria-checked={on} aria-label={label} className={`switch ${on ? 'on' : ''}`} onClick={() => onChange(!on)}>
        <span />
      </button>
    </div>
  )
}
