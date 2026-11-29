import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link, useOutletContext } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import {
  BellRing, Calendar, Check, CheckCircle2, Circle, CircleDot, FileText, Flag, Hourglass, ListChecks,
  MessageSquare, Pencil, Play, Plus, RotateCcw, Send, Target, Trash2, Users,
} from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { api, errorText } from '../lib/api.js'
import { daysUntil, fmtDate, fullName, timeAgo } from '../lib/format.js'
import { ease } from '../lib/hooks.js'
import Modal from '../components/Modal.jsx'
import { useToast } from '../components/Toast.jsx'
import { Avatar, Confirm, Empty, Field, PageHead, Segmented, Skeletons, Spinner } from '../components/ui.jsx'

const STATUS_ICON = { TODO: Circle, IN_PROGRESS: CircleDot, SUBMITTED: Hourglass, DONE: CheckCircle2 }
const byDue = (a, b) => (a.dueDate || '9999').localeCompare(b.dueDate || '9999') || b.id - a.id

export default function Tasks() {
  const { user } = useAuth()
  const { t } = useI18n()
  const toast = useToast()
  const { reloadSummary } = useOutletContext()
  const mentor = user.role === 'MENTOR'

  const [tasks, setTasks] = useState(null)
  const [tab, setTab] = useState('active')
  const [menteeFilter, setMenteeFilter] = useState('')
  const [mentees, setMentees] = useState([])
  const [form, setForm] = useState(null) // null | {} (new) | task (edit)
  const [detailId, setDetailId] = useState(null)
  const [note, setNote] = useState(null) // { task, status, kind }

  const load = useCallback(() => {
    const q = mentor && menteeFilter ? `?menteeId=${menteeFilter}` : ''
    return api(`/tasks${q}`)
      .then(setTasks)
      .catch((e) => {
        setTasks([])
        toast(errorText(t, e), 'error')
      })
  }, [mentor, menteeFilter]) // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    load()
  }, [load])

  useEffect(() => {
    if (!mentor) return
    api('/connections')
      .then((c) => setMentees(c.active.map((x) => x.user)))
      .catch(() => {})
  }, [mentor])

  const groups = useMemo(() => {
    const g = { active: [], review: [], done: [] }
    for (const task of tasks || []) {
      if (task.status === 'DONE') g.done.push(task)
      else if (task.status === 'SUBMITTED') g.review.push(task)
      else g.active.push(task)
    }
    g.active.sort(byDue)
    g.review.sort(byDue)
    g.done.sort((a, b) => new Date(b.completedAt || 0) - new Date(a.completedAt || 0))
    return g
  }, [tasks])

  const detail = tasks?.find((x) => x.id === detailId) || null
  const replace = (nt) => setTasks((s) => s.map((x) => (x.id === nt.id ? nt : x)))

  const setStatus = async (task, status, noteText) => {
    try {
      replace(await api(`/tasks/${task.id}/status`, { method: 'PATCH', body: { status, note: noteText || null } }))
      toast(t('tasks.statusChanged'))
      reloadSummary()
    } catch (e) {
      toast(errorText(t, e), 'error')
    }
  }

  const remind = async (task) => {
    try {
      replace(await api(`/tasks/${task.id}/remind`, { method: 'POST' }))
      toast(t('tasks.reminded'))
    } catch (e) {
      toast(errorText(t, e), 'error')
    }
  }

  const remove = async (task) => {
    try {
      await api(`/tasks/${task.id}`, { method: 'DELETE' })
      setTasks((s) => s.filter((x) => x.id !== task.id))
      setDetailId(null)
      reloadSummary()
    } catch (e) {
      toast(errorText(t, e), 'error')
      throw e
    }
  }

  const handlers = {
    onStatus: setStatus,
    onRemind: remind,
    onNote: (task, status, kind) => setNote({ task, status, kind }),
  }
  const list = groups[tab]

  return (
    <>
      <PageHead
        title={t('tasks.title')}
        subtitle={mentor ? t('tasks.subtitleMentor') : t('tasks.subtitleMentee')}
        actions={
          mentor && (
            <button type="button" className="btn btn-primary" onClick={() => setForm({})}>
              <Plus size={17} />
              {t('tasks.newTask')}
            </button>
          )
        }
      />

      <div className="toolbar">
        <Segmented
          id="task-tabs"
          value={tab}
          onChange={setTab}
          options={[
            { value: 'active', label: t('tasks.active'), count: groups.active.length },
            { value: 'review', label: mentor ? t('tasks.toReview') : t('tasks.review'), count: groups.review.length },
            { value: 'done', label: t('tasks.done'), count: groups.done.length },
          ]}
        />
        {mentor && mentees.length > 0 && (
          <select className="select select-sm" value={menteeFilter} onChange={(e) => setMenteeFilter(e.target.value)}>
            <option value="">{t('tasks.allMentees')}</option>
            {mentees.map((m) => (
              <option key={m.id} value={m.id}>
                {fullName(m)}
              </option>
            ))}
          </select>
        )}
      </div>

      {tasks === null ? (
        <Skeletons n={3} height={112} />
      ) : list.length === 0 ? (
        <Empty
          icon={ListChecks}
          title={t('tasks.empty')}
          hint={mentor ? t('tasks.emptyHintMentor') : t('tasks.emptyHintMentee')}
          action={
            mentor &&
            tab === 'active' && (
              <button type="button" className="btn btn-primary btn-sm" onClick={() => setForm({})}>
                <Plus size={16} />
                {t('tasks.newTask')}
              </button>
            )
          }
        />
      ) : (
        <div className="stack">
          <AnimatePresence initial={false} mode="popLayout">
            {list.map((task) => (
              <TaskCard key={task.id} task={task} mentor={mentor} onOpen={() => setDetailId(task.id)} {...handlers} />
            ))}
          </AnimatePresence>
        </div>
      )}

      <TaskForm
        open={!!form}
        task={form?.id ? form : null}
        mentees={mentees}
        onClose={() => setForm(null)}
        onSaved={(list, isNew) => {
          setTasks((s) => (isNew ? [...list, ...(s || [])] : (s || []).map((x) => list.find((n) => n.id === x.id) || x)))
          if (isNew) setTab('active')
        }}
      />

      <TaskDetail
        task={detail}
        mentor={mentor}
        onClose={() => setDetailId(null)}
        onEdit={() => {
          setForm(detail)
          setDetailId(null)
        }}
        onDelete={() => remove(detail)}
        {...handlers}
      />

      <NoteModal
        state={note}
        onClose={() => setNote(null)}
        onSubmit={async (text) => {
          await setStatus(note.task, note.status, text)
          setNote(null)
        }}
      />
    </>
  )
}

function DueChip({ task }) {
  const { t, lang } = useI18n()
  if (!task.dueDate) return null
  const d = daysUntil(task.dueDate)
  const open = task.status !== 'DONE'
  const overdue = open && d < 0
  const soon = open && d >= 0 && d <= 1
  const text = overdue ? t('tasks.overdue') : open && d === 0 ? t('tasks.today') : open && d === 1 ? t('tasks.tomorrow') : fmtDate(task.dueDate, lang)
  return (
    <span className={`chip ${overdue ? 'chip-bad' : soon ? 'chip-warn' : ''}`} title={fmtDate(task.dueDate, lang, { dateStyle: 'medium' })}>
      <Calendar size={12} />
      {text}
    </span>
  )
}

function TaskMeta({ task, mentor }) {
  const { t } = useI18n()
  const person = mentor ? task.mentee : task.mentor
  return (
    <div className="task-meta">
      <DueChip task={task} />
      <span className={`chip prio prio-${task.priority}`}>
        <Flag size={12} />
        {t(`tasks.p.${task.priority}`)}
      </span>
      {task.goalTitle && (
        <span className="chip">
          <Target size={12} />
          <span className="truncate">{task.goalTitle}</span>
        </span>
      )}
      {mentor && task.groupSize > 1 && (
        <span className="chip" title={t('tasks.group', { n: task.groupSize })}>
          <Users size={12} />
          {task.groupSize}
        </span>
      )}
      <span className="chip chip-person">
        <Avatar user={person} size={16} />
        {fullName(person)}
      </span>
    </div>
  )
}

function TaskActions({ task, mentor, onStatus, onRemind, onNote }) {
  const { t } = useI18n()
  if (mentor) {
    if (task.status === 'SUBMITTED') {
      return (
        <>
          <button type="button" className="btn btn-glass btn-sm" onClick={() => onNote(task, 'IN_PROGRESS', 'changes')}>
            <RotateCcw size={15} />
            {t('tasks.requestChanges')}
          </button>
          <button type="button" className="btn btn-primary btn-sm" onClick={() => onNote(task, 'DONE', 'approve')}>
            <Check size={15} />
            {t('tasks.approve')}
          </button>
        </>
      )
    }
    if (task.status === 'DONE') {
      return (
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => onStatus(task, 'IN_PROGRESS')}>
          <RotateCcw size={15} />
          {t('tasks.reopen')}
        </button>
      )
    }
    return (
      <button type="button" className="btn btn-glass btn-sm" onClick={() => onRemind(task)}>
        <BellRing size={15} />
        {t('tasks.remind')}
      </button>
    )
  }
  if (task.status === 'TODO') {
    return (
      <button type="button" className="btn btn-glass btn-sm" onClick={() => onStatus(task, 'IN_PROGRESS')}>
        <Play size={14} />
        {t('tasks.start')}
      </button>
    )
  }
  if (task.status === 'IN_PROGRESS') {
    return (
      <button type="button" className="btn btn-primary btn-sm" onClick={() => onNote(task, 'SUBMITTED', 'submit')}>
        <Send size={14} />
        {t('tasks.submit')}
      </button>
    )
  }
  if (task.status === 'SUBMITTED') {
    return (
      <span className="chip">
        <Hourglass size={13} />
        {t('tasks.waiting')}
      </span>
    )
  }
  return null
}

function TaskCard({ task, mentor, onOpen, ...handlers }) {
  const { t } = useI18n()
  const Icon = STATUS_ICON[task.status]
  return (
    <motion.div
      layout
      className={`task glass status-${task.status}`}
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      exit={{ opacity: 0, scale: 0.97, transition: { duration: 0.16 } }}
      transition={{ duration: 0.35, ease }}
    >
      <button type="button" className="task-open" onClick={onOpen}>
        <span className={`task-status s-${task.status}`} title={t(`tasks.s.${task.status}`)}>
          <Icon size={20} strokeWidth={1.9} />
        </span>
        <span className="task-main">
          <span className="task-title">{task.title}</span>
          {task.description && <span className="task-desc clamp-2">{task.description}</span>}
          <TaskMeta task={task} mentor={mentor} />
        </span>
      </button>
      <div className="task-actions">
        <TaskActions task={task} mentor={mentor} {...handlers} />
      </div>
    </motion.div>
  )
}

function TaskDetail({ task, mentor, onClose, onEdit, onDelete, ...handlers }) {
  const { t, lang } = useI18n()
  const [confirm, setConfirm] = useState(false)
  const Icon = task ? STATUS_ICON[task.status] : Circle
  return (
    <>
      <Modal
        open={!!task}
        onClose={onClose}
        title={
          task && (
            <span className={`row gap-8 s-${task.status}`}>
              <Icon size={18} />
              {t(`tasks.s.${task.status}`)}
            </span>
          )
        }
        footer={
          task && (
            <>
              {mentor && (
                <div className="row gap-4 mr-auto">
                  <button type="button" className="btn btn-ghost btn-icon btn-sm" onClick={onEdit} aria-label={t('common.edit')}>
                    <Pencil size={16} />
                  </button>
                  <button type="button" className="btn btn-ghost btn-icon btn-sm btn-danger-ghost" onClick={() => setConfirm(true)} aria-label={t('common.delete')}>
                    <Trash2 size={16} />
                  </button>
                </div>
              )}
              <TaskActions task={task} mentor={mentor} {...handlers} />
            </>
          )
        }
      >
        {task && (
          <div className="task-detail">
            <h2>{task.title}</h2>
            <TaskMeta task={task} mentor={mentor} />
            {task.description && <p className="pre">{task.description}</p>}
            {task.submissionNote && (
              <div className="note-block">
                <span className="note-label">
                  <FileText size={14} />
                  {t('tasks.submission')}
                </span>
                <p className="pre">{task.submissionNote}</p>
              </div>
            )}
            {task.feedback && (
              <div className="note-block">
                <span className="note-label">
                  <MessageSquare size={14} />
                  {t('tasks.feedback')}
                </span>
                <p className="pre">{task.feedback}</p>
              </div>
            )}
            <div className="row gap-12 wrap muted small">
              <Link to={`/app/u/${(mentor ? task.mentee : task.mentor).id}`} className="link">
                {mentor ? t('tasks.for', { name: fullName(task.mentee) }) : t('tasks.from', { name: fullName(task.mentor) })}
              </Link>
              {mentor && task.lastReminderAt && (
                <span className="row gap-4">
                  <BellRing size={13} />
                  {t('tasks.lastReminder', { time: timeAgo(task.lastReminderAt, lang) })}
                </span>
              )}
            </div>
          </div>
        )}
      </Modal>
      <Confirm open={confirm} onClose={() => setConfirm(false)} onConfirm={onDelete} title={t('tasks.deleteTitle')} />
    </>
  )
}

function NoteModal({ state, onClose, onSubmit }) {
  const { t } = useI18n()
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  useEffect(() => {
    if (state) setText('')
  }, [state])
  const kind = state?.kind
  const title = kind === 'submit' ? t('tasks.submit') : kind === 'approve' ? t('tasks.approve') : t('tasks.requestChanges')
  const run = async () => {
    setBusy(true)
    try {
      await onSubmit(text.trim())
    } finally {
      setBusy(false)
    }
  }
  return (
    <Modal
      open={!!state}
      onClose={onClose}
      title={title}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t('common.cancel')}
          </button>
          <button type="button" className="btn btn-primary" onClick={run} disabled={busy}>
            {busy ? <Spinner /> : title}
          </button>
        </>
      }
    >
      {state && <p className="note-target">{state.task.title}</p>}
      <Field label={`${kind === 'submit' ? t('tasks.submitNote') : t('tasks.feedbackNote')} · ${t('common.optional')}`}>
        <textarea
          className="textarea"
          rows={5}
          maxLength={2000}
          value={text}
          onChange={(e) => setText(e.target.value)}
          placeholder={kind === 'submit' ? t('tasks.submitPh') : t('tasks.feedbackPh')}
        />
      </Field>
    </Modal>
  )
}

const BLANK = { title: '', description: '', dueDate: '', priority: 'MEDIUM', goalId: '' }

function TaskForm({ open, task, mentees, onClose, onSaved }) {
  const { t } = useI18n()
  const toast = useToast()
  const [f, setF] = useState(BLANK)
  const [selected, setSelected] = useState([])
  const [goals, setGoals] = useState([])
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!open) return
    if (task) {
      setF({
        title: task.title,
        description: task.description || '',
        dueDate: task.dueDate || '',
        priority: task.priority,
        goalId: task.goalId ? String(task.goalId) : '',
      })
      setSelected([task.mentee.id])
    } else {
      setF(BLANK)
      setSelected(mentees.length === 1 ? [mentees[0].id] : [])
    }
  }, [open, task]) // eslint-disable-line react-hooks/exhaustive-deps

  // A goal belongs to one mentee, so it can only be linked when exactly one is selected.
  const single = selected.length === 1 ? selected[0] : null

  useEffect(() => {
    if (!open || !single) {
      setGoals([])
      return
    }
    api(`/goals?menteeId=${single}`)
      .then((g) => setGoals(g.filter((x) => x.status === 'ACTIVE' || String(x.id) === f.goalId)))
      .catch(() => setGoals([]))
  }, [open, single]) // eslint-disable-line react-hooks/exhaustive-deps

  const set = (k) => (e) => setF((s) => ({ ...s, [k]: e.target.value }))
  const all = mentees.length > 0 && selected.length === mentees.length
  const changeSelection = (next) => {
    setSelected(next)
    setF((s) => ({ ...s, goalId: '' }))
  }
  const toggle = (id) => changeSelection(selected.includes(id) ? selected.filter((x) => x !== id) : [...selected, id])

  const submit = async (e) => {
    e.preventDefault()
    if (!task && selected.length === 0) {
      toast(t('errors.mentee_required'), 'error')
      return
    }
    setBusy(true)
    const body = {
      menteeIds: selected,
      title: f.title,
      description: f.description,
      dueDate: f.dueDate || null,
      priority: f.priority,
      goalId: single && f.goalId ? Number(f.goalId) : null,
    }
    try {
      if (task) {
        onSaved([await api(`/tasks/${task.id}`, { method: 'PUT', body })], false)
        toast(t('tasks.updated'))
      } else {
        const created = await api('/tasks', { method: 'POST', body })
        onSaved(created, true)
        toast(created.length > 1 ? t('tasks.createdMany', { n: created.length }) : t('tasks.created'))
      }
      onClose()
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setBusy(false)
    }
  }

  const blocked = !task && mentees.length === 0

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={task ? t('tasks.editTask') : t('tasks.newTask')}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t('common.cancel')}
          </button>
          <button type="submit" form="task-form" className="btn btn-primary" disabled={busy || blocked}>
            {busy ? <Spinner /> : task ? t('common.save') : t('common.create')}
          </button>
        </>
      }
    >
      <form id="task-form" className="form" onSubmit={submit}>
        {task ? (
          <div className="assignee-fixed">
            <Avatar user={task.mentee} size={28} />
            <span>{t('tasks.for', { name: fullName(task.mentee) })}</span>
          </div>
        ) : blocked ? (
          <p className="notice">{t('tasks.noMentees')}</p>
        ) : (
          <Field as="div" label={t('tasks.assignTo')} hint={selected.length ? t('tasks.selectedCount', { n: selected.length }) : undefined}>
            <div className="pick-list assignees">
              {mentees.length > 1 && (
                <button type="button" className={`pick ${all ? 'on' : ''}`} onClick={() => changeSelection(all ? [] : mentees.map((m) => m.id))}>
                  <span className="pick-all-icon">
                    <Users size={16} />
                  </span>
                  <span className="pick-text">
                    <strong>{t('tasks.allMentees')}</strong>
                    <span>{t('tasks.menteesCount', { n: mentees.length })}</span>
                  </span>
                  <span className="check">{all && <Check size={13} strokeWidth={3} />}</span>
                </button>
              )}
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
          </Field>
        )}
        <Field label={t('tasks.name')}>
          <input className="input" required maxLength={200} value={f.title} onChange={set('title')} placeholder={t('tasks.namePh')} />
        </Field>
        <Field label={t('tasks.description')}>
          <textarea
            className="textarea"
            rows={4}
            maxLength={4000}
            value={f.description}
            onChange={set('description')}
            placeholder={t('tasks.descriptionPh')}
          />
        </Field>
        <div className="grid-2">
          <Field label={t('tasks.dueDate')}>
            <input type="date" className="input" value={f.dueDate} onChange={set('dueDate')} />
          </Field>
          <Field as="div" label={t('tasks.priority')}>
            <Segmented
              id="task-priority"
              value={f.priority}
              onChange={(v) => setF((s) => ({ ...s, priority: v }))}
              options={['LOW', 'MEDIUM', 'HIGH'].map((p) => ({ value: p, label: t(`tasks.p.${p}`) }))}
            />
          </Field>
        </div>
        {single && goals.length > 0 && (
          <Field label={t('tasks.goalLink')} hint={t('tasks.goalHint')}>
            <select className="select" value={f.goalId} onChange={set('goalId')}>
              <option value="">{t('tasks.goalNone')}</option>
              {goals.map((g) => (
                <option key={g.id} value={g.id}>
                  {g.title}
                </option>
              ))}
            </select>
          </Field>
        )}
      </form>
    </Modal>
  )
}
