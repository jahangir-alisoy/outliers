import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import {
  AlertCircle, Calendar, Check, CheckCircle2, ChevronLeft, ChevronRight, CircleDot, Flag, GraduationCap,
  Hourglass, Layers, ListChecks, MessageCircle, Pencil, Plus, Target, Trash2, Trophy, X,
} from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { api, errorText } from '../lib/api.js'
import { daysUntil, fmtDate, fullName, timeAgo } from '../lib/format.js'
import { ease } from '../lib/hooks.js'
import { ACHIEVEMENT_ICONS } from '../lib/icons.js'
import Modal from '../components/Modal.jsx'
import MenteePicker from '../components/MenteePicker.jsx'
import { useToast } from '../components/Toast.jsx'
import { Avatar, Confirm, Empty, Field, PageHead, ProgressRing, Segmented, Skeletons, Spinner, UserName } from '../components/ui.jsx'

const ACT_ICONS = { TASK_DONE: CheckCircle2, TASK_ASSIGNED: ListChecks, GOAL_ACHIEVED: Target, GOAL_SET: Flag, ACHIEVEMENT: Trophy }

export default function Track() {
  const { user } = useAuth()
  const { id } = useParams()
  if (user.role === 'MENTOR' && !id) return <MenteesOverview />
  return <TrackView key={id || 'me'} menteeId={id ? Number(id) : null} />
}

function MenteesOverview() {
  const { t } = useI18n()
  const [list, setList] = useState(null)
  const [groups, setGroups] = useState([])
  const [filter, setFilter] = useState('all')
  const [editing, setEditing] = useState(null)

  useEffect(() => {
    api('/track/mentees')
      .then(setList)
      .catch(() => setList([]))
    api('/groups')
      .then(setGroups)
      .catch(() => {})
  }, [])

  const group = groups.find((g) => String(g.id) === filter)
  const shown = list && group ? list.filter((m) => group.members.some((x) => x.id === m.mentee.id)) : list
  const groupsOf = (id) => groups.filter((g) => g.members.some((x) => x.id === id))

  const saved = (g, removed) => {
    setGroups((s) => (removed ? s.filter((x) => x.id !== g.id) : [...s.filter((x) => x.id !== g.id), g].sort((a, b) => a.name.localeCompare(b.name))))
    setFilter(removed ? 'all' : String(g.id))
  }

  return (
    <>
      <PageHead
        title={t('track.menteesTitle')}
        subtitle={t('track.menteesSubtitle')}
        actions={
          list?.length > 0 && (
            <button type="button" className="btn btn-primary" onClick={() => setEditing({})}>
              <Plus size={17} />
              {t('groups.new')}
            </button>
          )
        }
      />
      {list === null ? (
        <Skeletons n={3} height={124} />
      ) : list.length === 0 ? (
        <Empty
          icon={GraduationCap}
          title={t('track.noMentees')}
          hint={t('track.noMenteesHint')}
          action={
            <Link to="/app/people" className="btn btn-primary btn-sm">
              {t('people.discover')}
            </Link>
          }
        />
      ) : (
        <>
          {groups.length > 0 && (
            <div className="toolbar">
              <Segmented
                id="mentee-groups"
                value={group ? filter : 'all'}
                onChange={setFilter}
                options={[
                  { value: 'all', label: t('groups.all'), count: list.length },
                  ...groups.map((g) => ({ value: String(g.id), label: g.name, count: g.members.length })),
                ]}
              />
              {group && (
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(group)}>
                  <Pencil size={15} />
                  {t('groups.edit')}
                </button>
              )}
            </div>
          )}
          {shown.length === 0 ? (
            <Empty
              icon={Layers}
              title={t('groups.empty')}
              action={
                <button type="button" className="btn btn-primary btn-sm" onClick={() => setEditing(group)}>
                  <Plus size={16} />
                  {t('groups.addMentees')}
                </button>
              }
            />
          ) : (
            <div className="mentee-grid">
              {shown.map((m, i) => (
                <motion.div key={m.mentee.id} initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: i * 0.05, duration: 0.4, ease }}>
                  <Link to={`/app/track/${m.mentee.id}`} className="mentee-card glass">
                    <div className="mentee-top">
                      <Avatar user={m.mentee} size={46} />
                      <div className="mentee-id">
                        <UserName user={m.mentee} />
                        <span>{m.mentee.headline || t('roles.MENTEE')}</span>
                      </div>
                      <ProgressRing value={m.stats.completion} size={54} stroke={5} />
                    </div>
                    {!group && groupsOf(m.mentee.id).length > 0 && (
                      <div className="mentee-tags">
                        {groupsOf(m.mentee.id).map((g) => (
                          <span key={g.id} className="chip">
                            <Layers size={12} />
                            {g.name}
                          </span>
                        ))}
                      </div>
                    )}
                    <div className="mini-stats">
                      <span title={t('track.done')}>
                        <CheckCircle2 size={14} />
                        {m.stats.tasksDone}
                      </span>
                      <span title={t('track.open')}>
                        <CircleDot size={14} />
                        {m.stats.tasksTodo + m.stats.tasksInProgress}
                      </span>
                      <span title={t('track.inReview')} className={m.stats.tasksSubmitted > 0 ? 'attn' : ''}>
                        <Hourglass size={14} />
                        {m.stats.tasksSubmitted}
                      </span>
                      <span title={t('track.overdue')} className={m.stats.tasksOverdue > 0 ? 'bad' : ''}>
                        <AlertCircle size={14} />
                        {m.stats.tasksOverdue}
                      </span>
                      <span title={t('track.achievements')}>
                        <Trophy size={14} />
                        {m.stats.achievements}
                      </span>
                    </div>
                  </Link>
                </motion.div>
              ))}
            </div>
          )}
        </>
      )}
      <GroupForm
        open={!!editing}
        group={editing?.id ? editing : null}
        mentees={(list || []).map((m) => m.mentee)}
        onClose={() => setEditing(null)}
        onSaved={saved}
      />
    </>
  )
}

function GroupForm({ open, group, mentees, onClose, onSaved }) {
  const { t } = useI18n()
  const toast = useToast()
  const [name, setName] = useState('')
  const [selected, setSelected] = useState([])
  const [busy, setBusy] = useState(false)
  const [confirm, setConfirm] = useState(false)

  useEffect(() => {
    if (!open) return
    setName(group?.name || '')
    setSelected(group ? group.members.map((m) => m.id) : [])
  }, [open, group])

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      const body = { name, memberIds: selected }
      const saved = group ? await api(`/groups/${group.id}`, { method: 'PUT', body }) : await api('/groups', { method: 'POST', body })
      onSaved(saved, false)
      toast(group ? t('groups.saved') : t('groups.created'))
      onClose()
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setBusy(false)
    }
  }

  const remove = async () => {
    try {
      await api(`/groups/${group.id}`, { method: 'DELETE' })
    } catch (ex) {
      toast(errorText(t, ex), 'error')
      throw ex
    }
    onSaved(group, true)
    toast(t('groups.deleted'))
    onClose()
  }

  return (
    <>
      <Modal
        open={open}
        onClose={onClose}
        title={group ? t('groups.edit') : t('groups.new')}
        footer={
          <>
            {group && (
              <button type="button" className="btn btn-ghost btn-danger-ghost mr-auto" onClick={() => setConfirm(true)}>
                <Trash2 size={16} />
                {t('common.delete')}
              </button>
            )}
            <button type="button" className="btn btn-ghost" onClick={onClose}>
              {t('common.cancel')}
            </button>
            <button type="submit" form="group-form" className="btn btn-primary" disabled={busy || !name.trim()}>
              {busy ? <Spinner /> : group ? t('common.save') : t('common.create')}
            </button>
          </>
        }
      >
        <form id="group-form" className="form" onSubmit={submit}>
          <Field label={t('groups.name')}>
            <input className="input" required maxLength={60} value={name} onChange={(e) => setName(e.target.value)} placeholder={t('groups.namePh')} />
          </Field>
          <Field as="div" label={t('groups.members')} hint={selected.length ? t('tasks.selectedCount', { n: selected.length }) : undefined}>
            <MenteePicker mentees={mentees} selected={selected} onChange={setSelected} />
          </Field>
        </form>
      </Modal>
      <Confirm
        open={confirm}
        onClose={() => setConfirm(false)}
        title={t('groups.deleteTitle')}
        text={t('groups.deleteText')}
        confirmLabel={t('common.delete')}
        onConfirm={remove}
      />
    </>
  )
}

function TrackView({ menteeId }) {
  const { user } = useAuth()
  const { t, lang } = useI18n()
  const toast = useToast()
  const mentor = user.role === 'MENTOR'
  const [data, setData] = useState(null)
  const [failed, setFailed] = useState(false)
  const [goalForm, setGoalForm] = useState(null)
  const [award, setAward] = useState(false)
  const [confirm, setConfirm] = useState(null)

  const load = useCallback(
    () =>
      api(`/track${menteeId ? `?menteeId=${menteeId}` : ''}`)
        .then(setData)
        .catch(() => setFailed(true)),
    [menteeId],
  )

  useEffect(() => {
    load()
  }, [load])

  if (failed) {
    return (
      <Empty
        icon={AlertCircle}
        title={t('errors.forbidden')}
        action={
          <Link to="/app/track" className="btn btn-glass btn-sm">
            {t('common.back')}
          </Link>
        }
      />
    )
  }
  if (!data) {
    return (
      <>
        <div className="skeleton" style={{ height: 44, width: 240, marginBottom: 24 }} />
        <Skeletons n={3} height={170} />
      </>
    )
  }

  const s = data.stats

  const toggleGoal = async (g) => {
    try {
      await api(`/goals/${g.id}/status`, { method: 'PATCH', body: { status: g.status === 'ACHIEVED' ? 'ACTIVE' : 'ACHIEVED' } })
      if (g.status !== 'ACHIEVED') toast(t('track.goalShared'))
      load()
    } catch (e) {
      toast(errorText(t, e), 'error')
    }
  }

  const runConfirm = async () => {
    try {
      if (confirm.kind === 'goal') await api(`/goals/${confirm.item.id}`, { method: 'DELETE' })
      else await api(`/achievements/${confirm.item.id}`, { method: 'DELETE' })
      load()
    } catch (e) {
      toast(errorText(t, e), 'error')
      throw e
    }
  }

  return (
    <>
      {mentor && (
        <Link to="/app/track" className="back-link">
          <ChevronLeft size={16} />
          {t('track.allMentees')}
        </Link>
      )}
      <PageHead
        title={mentor ? <UserName user={data.mentee} as="span" /> : t('track.title')}
        subtitle={mentor ? data.mentee.headline || t('roles.MENTEE') : t('track.subtitle')}
        actions={
          mentor && (
            <>
              <Link to={`/app/chat/${data.mentee.id}`} className="btn btn-glass btn-icon" aria-label={t('people.message')} title={t('people.message')}>
                <MessageCircle size={18} />
              </Link>
              <button type="button" className="btn btn-primary" onClick={() => setAward(true)}>
                <Trophy size={16} />
                {t('track.award')}
              </button>
            </>
          )
        }
      />

      <section className="track-hero glass">
        <div className="track-ring">
          <ProgressRing value={s.completion} size={136} stroke={11} label={t('track.completion')} />
          <span className="muted small">{t('track.tasksLinked', { done: s.tasksDone, total: s.tasksTotal })}</span>
        </div>
        <div className="stat-grid">
          <Stat icon={CheckCircle2} value={s.tasksDone} label={t('track.done')} />
          <Stat icon={CircleDot} value={s.tasksTodo + s.tasksInProgress} label={t('track.open')} />
          <Stat icon={Hourglass} value={s.tasksSubmitted} label={t('track.inReview')} />
          <Stat icon={AlertCircle} value={s.tasksOverdue} label={t('track.overdue')} tone={s.tasksOverdue > 0 ? 'bad' : ''} />
          <Stat icon={Target} value={`${s.goalsAchieved}/${s.goalsAchieved + s.goalsActive}`} label={t('track.goals')} />
          <Stat icon={Trophy} value={s.achievements} label={t('track.achievements')} />
        </div>
      </section>

      <div className="track-grid">
        <section className="card glass">
          <div className="card-head">
            <div>
              <h3>{t('track.weekly')}</h3>
              <span className="muted small">{t('track.weeklyHint')}</span>
            </div>
          </div>
          <WeekBars weeks={data.weeks} />
        </section>
        <section className="card glass">
          <div className="card-head">
            <h3>{t('track.upcoming')}</h3>
            <Link to="/app/tasks" className="btn btn-ghost btn-sm">
              {t('nav.tasks')}
              <ChevronRight size={15} />
            </Link>
          </div>
          {data.upcoming.length === 0 ? (
            <p className="muted">{t('track.noUpcoming')}</p>
          ) : (
            <ul className="upcoming">
              {data.upcoming.map((task) => {
                const d = daysUntil(task.dueDate)
                return (
                  <li key={task.id}>
                    <span className={`up-dot s-${task.status}`} />
                    <span className="truncate">{task.title}</span>
                    {task.dueDate && (
                      <span className={`up-date ${d < 0 ? 'bad' : ''}`}>{d < 0 ? t('tasks.overdue') : fmtDate(task.dueDate, lang)}</span>
                    )}
                  </li>
                )
              })}
            </ul>
          )}
        </section>
      </div>

      <section className="card glass">
        <div className="card-head">
          <h3>{t('track.goals')}</h3>
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => setGoalForm({})}>
            <Plus size={15} />
            {t('track.addGoal')}
          </button>
        </div>
        {data.goals.length === 0 ? (
          <Empty compact icon={Flag} title={t('track.noGoals')} hint={t('track.noGoalsHint')} />
        ) : (
          <div className="goals">
            {data.goals.map((g, i) => (
              <GoalRow
                key={g.id}
                goal={g}
                index={i}
                onToggle={() => toggleGoal(g)}
                onEdit={() => setGoalForm(g)}
                onDelete={() => setConfirm({ kind: 'goal', item: g })}
              />
            ))}
          </div>
        )}
      </section>

      <section className="card glass">
        <div className="card-head">
          <h3>{t('track.achievements')}</h3>
          {mentor && (
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => setAward(true)}>
              <Plus size={15} />
              {t('track.award')}
            </button>
          )}
        </div>
        {data.achievements.length === 0 ? (
          <Empty compact icon={Trophy} title={t('track.noAchievements')} hint={t('track.noAchievementsHint')} />
        ) : (
          <div className="achievements">
            {data.achievements.map((a, i) => {
              const Icon = ACHIEVEMENT_ICONS[a.icon] || Trophy
              return (
                <motion.div
                  key={a.id}
                  className="ach"
                  initial={{ opacity: 0, y: 10, scale: 0.96 }}
                  animate={{ opacity: 1, y: 0, scale: 1 }}
                  transition={{ delay: i * 0.04, duration: 0.4, ease }}
                >
                  <div className="ach-icon">
                    <Icon size={22} strokeWidth={1.7} />
                  </div>
                  <strong>{a.title}</strong>
                  {a.description && <p>{a.description}</p>}
                  <span className="meta">
                    {fullName(a.mentor)} · {fmtDate(a.createdAt, lang)}
                  </span>
                  {mentor && a.mentor.id === user.id && (
                    <button
                      type="button"
                      className="btn btn-ghost btn-icon btn-xs ach-del"
                      onClick={() => setConfirm({ kind: 'ach', item: a })}
                      aria-label={t('common.remove')}
                    >
                      <X size={13} />
                    </button>
                  )}
                </motion.div>
              )
            })}
          </div>
        )}
      </section>

      <section className="card glass">
        <div className="card-head">
          <h3>{t('track.activity')}</h3>
        </div>
        {data.activity.length === 0 ? (
          <p className="muted">{t('track.noActivity')}</p>
        ) : (
          <ol className="timeline">
            {data.activity.map((a, i) => {
              const Icon = ACT_ICONS[a.type] || CircleDot
              return (
                <li key={`${a.type}-${a.at}-${i}`}>
                  <span className="tl-icon">
                    <Icon size={14} />
                  </span>
                  <div className="tl-text">
                    <strong>{a.title}</strong>
                    <span>
                      {t(`track.act.${a.type}`)} · {timeAgo(a.at, lang)}
                    </span>
                  </div>
                </li>
              )
            })}
          </ol>
        )}
      </section>

      <GoalForm open={!!goalForm} goal={goalForm?.id ? goalForm : null} menteeId={data.mentee.id} onClose={() => setGoalForm(null)} onSaved={load} />
      <AwardForm open={award} menteeId={data.mentee.id} onClose={() => setAward(false)} onSaved={load} />
      <Confirm
        open={!!confirm}
        onClose={() => setConfirm(null)}
        onConfirm={runConfirm}
        title={confirm?.kind === 'ach' ? t('track.deleteAchievement') : t('track.deleteGoal')}
      />
    </>
  )
}

function Stat({ icon: Icon, value, label, tone }) {
  return (
    <div className={`stat ${tone ? `stat-${tone}` : ''}`}>
      <span className="stat-label">
        <Icon size={14} strokeWidth={1.9} />
        {label}
      </span>
      <strong>{value}</strong>
    </div>
  )
}

function WeekBars({ weeks }) {
  const { t, lang } = useI18n()
  const [hover, setHover] = useState(null)
  const max = Math.max(1, ...weeks.map((w) => w.done))
  const last = weeks.length - 1
  return (
    <div className="bars" role="img" aria-label={weeks.map((w) => `${fmtDate(w.start, lang)}: ${w.done}`).join(', ')}>
      {weeks.map((w, i) => {
        const pct = (w.done / max) * 100
        const show = hover === i || (hover === null && i === last)
        return (
          <div
            key={w.start}
            className={`bar-col ${i === last ? 'current' : ''} ${hover === i ? 'hover' : ''}`}
            onMouseEnter={() => setHover(i)}
            onMouseLeave={() => setHover(null)}
            onFocus={() => setHover(i)}
            onBlur={() => setHover(null)}
            tabIndex={0}
          >
            <div className="bar-area">
              <motion.div
                className="bar"
                initial={{ height: 0 }}
                animate={{ height: `${pct}%` }}
                transition={{ delay: i * 0.04, duration: 0.6, ease }}
              />
              {show && (
                <span className={`bar-tip ${i === 0 ? 'left' : i === last ? 'right' : ''}`} style={{ bottom: `calc(${pct}% + 6px)` }}>
                  <strong>{w.done}</strong>
                  {hover === i && <span>{t('track.week', { date: fmtDate(w.start, lang) })}</span>}
                </span>
              )}
            </div>
            <span className="bar-label">{fmtDate(w.start, lang)}</span>
          </div>
        )
      })}
    </div>
  )
}

function GoalRow({ goal, index, onToggle, onEdit, onDelete }) {
  const { t, lang } = useI18n()
  const achieved = goal.status === 'ACHIEVED'
  return (
    <motion.div
      className={`goal ${achieved ? 'achieved' : ''}`}
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ delay: index * 0.04, duration: 0.35, ease }}
    >
      <div className="goal-top">
        <button
          type="button"
          className={`goal-check ${achieved ? 'on' : ''}`}
          onClick={onToggle}
          title={achieved ? t('track.markActive') : t('track.markAchieved')}
          aria-pressed={achieved}
        >
          <AnimatePresence initial={false}>
            {achieved && (
              <motion.span
                className="icon-swap"
                initial={{ scale: 0 }}
                animate={{ scale: 1 }}
                exit={{ scale: 0 }}
                transition={{ type: 'spring', stiffness: 600, damping: 20 }}
              >
                <Check size={14} strokeWidth={3} />
              </motion.span>
            )}
          </AnimatePresence>
        </button>
        <div className="goal-text">
          <strong>{goal.title}</strong>
          {goal.description && <p>{goal.description}</p>}
        </div>
        <div className="goal-tools">
          <button type="button" className="btn btn-ghost btn-icon btn-xs" onClick={onEdit} aria-label={t('common.edit')}>
            <Pencil size={14} />
          </button>
          <button type="button" className="btn btn-ghost btn-icon btn-xs" onClick={onDelete} aria-label={t('common.delete')}>
            <Trash2 size={14} />
          </button>
        </div>
      </div>
      <div className="progress">
        <motion.div className="progress-fill" initial={{ width: 0 }} animate={{ width: `${goal.progress}%` }} transition={{ duration: 0.8, ease }} />
      </div>
      <div className="goal-foot">
        <span>
          {goal.tasksTotal > 0
            ? t('track.tasksLinked', { done: goal.tasksDone, total: goal.tasksTotal })
            : achieved
              ? t('track.achieved')
              : ''}
        </span>
        <span className="row gap-10">
          {goal.targetDate && (
            <span className="row gap-4">
              <Calendar size={12} />
              {fmtDate(goal.targetDate, lang)}
            </span>
          )}
          <strong>{goal.progress}%</strong>
        </span>
      </div>
    </motion.div>
  )
}

function GoalForm({ open, goal, menteeId, onClose, onSaved }) {
  const { t } = useI18n()
  const toast = useToast()
  const [f, setF] = useState({ title: '', description: '', targetDate: '' })
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (open) setF({ title: goal?.title || '', description: goal?.description || '', targetDate: goal?.targetDate || '' })
  }, [open, goal])

  const set = (k) => (e) => setF((s) => ({ ...s, [k]: e.target.value }))

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    const body = { menteeId, title: f.title, description: f.description, targetDate: f.targetDate || null }
    try {
      if (goal) await api(`/goals/${goal.id}`, { method: 'PUT', body })
      else await api('/goals', { method: 'POST', body })
      toast(t('common.saved'))
      onSaved()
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
      title={goal ? t('track.editGoal') : t('track.addGoal')}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t('common.cancel')}
          </button>
          <button type="submit" form="goal-form" className="btn btn-primary" disabled={busy}>
            {busy ? <Spinner /> : t('common.save')}
          </button>
        </>
      }
    >
      <form id="goal-form" className="form" onSubmit={submit}>
        <Field label={t('track.goalTitle')}>
          <input className="input" required maxLength={200} value={f.title} onChange={set('title')} placeholder={t('track.goalTitlePh')} />
        </Field>
        <Field label={t('track.goalDesc')}>
          <textarea className="textarea" rows={3} maxLength={2000} value={f.description} onChange={set('description')} />
        </Field>
        <Field label={t('track.targetDate')}>
          <input type="date" className="input" value={f.targetDate} onChange={set('targetDate')} />
        </Field>
      </form>
    </Modal>
  )
}

function AwardForm({ open, menteeId, onClose, onSaved }) {
  const { t } = useI18n()
  const toast = useToast()
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [icon, setIcon] = useState('trophy')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (open) {
      setTitle('')
      setDescription('')
      setIcon('trophy')
    }
  }, [open])

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      await api('/achievements', { method: 'POST', body: { menteeId, title, description, icon } })
      toast(t('track.awarded'))
      onSaved()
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
      title={t('track.award')}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t('common.cancel')}
          </button>
          <button type="submit" form="award-form" className="btn btn-primary" disabled={busy}>
            {busy ? <Spinner /> : t('track.award')}
          </button>
        </>
      }
    >
      <form id="award-form" className="form" onSubmit={submit}>
        <Field as="div" label={t('track.icon')}>
          <div className="icon-grid">
            {Object.entries(ACHIEVEMENT_ICONS).map(([key, Icon]) => (
              <button type="button" key={key} className={`icon-opt ${icon === key ? 'on' : ''}`} onClick={() => setIcon(key)} aria-label={key} aria-pressed={icon === key}>
                <Icon size={20} strokeWidth={1.8} />
              </button>
            ))}
          </div>
        </Field>
        <Field label={t('track.awardTitle')}>
          <input className="input" required maxLength={120} value={title} onChange={(e) => setTitle(e.target.value)} placeholder={t('track.awardTitlePh')} />
        </Field>
        <Field label={t('track.awardDesc')}>
          <textarea className="textarea" rows={3} maxLength={1000} value={description} onChange={(e) => setDescription(e.target.value)} />
        </Field>
      </form>
    </Modal>
  )
}
