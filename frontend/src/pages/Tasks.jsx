import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link, useOutletContext } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import {
  ArrowUpRight, BellRing, Calendar, Check, CheckCircle2, Circle, CircleDot, ClipboardCheck, Download, File,
  FileArchive, FileImage, FileText, Flag, Hourglass, Link2, ListChecks, MessageSquare, Paperclip, Pencil, Play, Plus,
  RotateCcw, Send, Target, Trash2, Users, X,
} from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { api, errorText, upload } from '../lib/api.js'
import { daysUntil, fmtDate, fmtSize, fullName, linkLabel, timeAgo } from '../lib/format.js'
import { ease } from '../lib/hooks.js'
import Modal from '../components/Modal.jsx'
import { useToast } from '../components/Toast.jsx'
import { Avatar, Confirm, Empty, Field, PageHead, Segmented, Skeletons, Spinner } from '../components/ui.jsx'
import { useAuth } from '../auth.jsx'

const STATUS_ICON = { TODO: Circle, IN_PROGRESS: CircleDot, SUBMITTED: Hourglass, DONE: CheckCircle2 }
const byDue = (a, b) => (a.dueDate || '9999').localeCompare(b.dueDate || '9999') || b.id - a.id
const FILE_ACCEPT = '.pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.odt,.ods,.odp,.rtf,.txt,.md,.csv,.zip,.png,.jpg,.jpeg,.webp,.gif'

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
  const [submitting, setSubmitting] = useState(null)
  const [reviewing, setReviewing] = useState(null)
  const [reminding, setReminding] = useState(null)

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
  const changed = (nt) => {
    replace(nt)
    reloadSummary()
  }

  const setStatus = async (task, status) => {
    try {
      changed(await api(`/tasks/${task.id}/status`, { method: 'PATCH', body: { status } }))
      toast(t('tasks.statusChanged'))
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

  const handlers = { onStatus: setStatus, onRemind: setReminding, onSubmit: setSubmitting, onReview: setReviewing }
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
        onSaved={(saved, isNew) => {
          setTasks((s) => (isNew ? [...saved, ...(s || [])] : (s || []).map((x) => saved.find((n) => n.id === x.id) || x)))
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

      <SubmitModal task={submitting} onClose={() => setSubmitting(null)} onDone={changed} />
      <ReviewModal task={reviewing} onClose={() => setReviewing(null)} onDone={changed} />
      <RemindModal task={reminding} onClose={() => setReminding(null)} onDone={(list) => list.forEach(replace)} />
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
  const latest = task.submissions?.[task.submissions.length - 1]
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
      {task.status === 'SUBMITTED' && latest?.files.length > 0 && (
        <span className="chip" title={t('tasks.files')}>
          <Paperclip size={12} />
          {latest.files.length}
        </span>
      )}
      {task.status === 'SUBMITTED' && latest?.links.length > 0 && (
        <span className="chip" title={t('tasks.links')}>
          <Link2 size={12} />
          {latest.links.length}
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

function TaskActions({ task, mentor, onStatus, onRemind, onSubmit, onReview }) {
  const { t } = useI18n()
  if (mentor) {
    if (task.status === 'SUBMITTED') {
      return (
        <button type="button" className="btn btn-primary btn-sm" onClick={() => onReview(task)}>
          <ClipboardCheck size={15} />
          {t('tasks.reviewAction')}
        </button>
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
      <button type="button" className="btn btn-primary btn-sm" onClick={() => onSubmit(task)}>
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

function FileIcon({ name, size = 16 }) {
  const ext = name.split('.').pop().toLowerCase()
  if (['png', 'jpg', 'jpeg', 'webp', 'gif'].includes(ext)) return <FileImage size={size} />
  if (ext === 'zip') return <FileArchive size={size} />
  if (['pdf', 'doc', 'docx', 'odt', 'rtf', 'txt', 'md'].includes(ext)) return <FileText size={size} />
  return <File size={size} />
}

/** One round of review: what the mentee sent and what the mentor answered. */
function SubmissionView({ s, n }) {
  const { t, lang } = useI18n()
  return (
    <div className="submission">
      <div className="submission-head">
        {n && <span className="submission-n">#{n}</span>}
        <span className="meta">{t('tasks.submittedAgo', { time: timeAgo(s.createdAt, lang) })}</span>
        {s.outcome && (
          <span className={`chip ${s.outcome === 'APPROVED' ? 'chip-ok' : 'chip-warn'}`}>
            {s.outcome === 'APPROVED' ? <Check size={12} /> : <RotateCcw size={12} />}
            {t(`tasks.outcome.${s.outcome}`)}
          </span>
        )}
      </div>
      {s.note && <p className="pre submission-note">{s.note}</p>}
      {s.links.length > 0 && (
        <div className="sub-links">
          {s.links.map((l) => (
            <a key={l} href={l} target="_blank" rel="noopener noreferrer" className="sub-link">
              <Link2 size={15} />
              <span className="truncate">{linkLabel(l)}</span>
              <ArrowUpRight size={14} />
            </a>
          ))}
        </div>
      )}
      {s.files.length > 0 && (
        <div className="sub-files">
          {s.files.map((f) => (
            <a key={f.url} href={f.url} download={f.name} className="sub-file">
              <FileIcon name={f.name} />
              <span className="truncate">{f.name}</span>
              <span className="meta">{fmtSize(f.size)}</span>
              <Download size={14} />
            </a>
          ))}
        </div>
      )}
      {s.feedback && (
        <div className="sub-feedback">
          <MessageSquare size={14} />
          <p className="pre">{s.feedback}</p>
        </div>
      )}
    </div>
  )
}

function TaskDetail({ task, mentor, onClose, onEdit, onDelete, ...handlers }) {
  const { t, lang } = useI18n()
  const [confirm, setConfirm] = useState(false)
  const Icon = task ? STATUS_ICON[task.status] : Circle
  const rounds = task?.submissions || []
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
            {rounds.length > 0 ? (
              <div className="submissions">
                <span className="note-label">
                  <FileText size={14} />
                  {t('tasks.submissions')}
                </span>
                {rounds.map((s, i) => (
                  <SubmissionView key={s.id} s={s} n={rounds.length > 1 ? i + 1 : null} />
                ))}
              </div>
            ) : (
              task.feedback && (
                <div className="note-block">
                  <span className="note-label">
                    <MessageSquare size={14} />
                    {t('tasks.feedback')}
                  </span>
                  <p className="pre">{task.feedback}</p>
                </div>
              )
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

/** Mentee: send a message, links and files for review. */
function SubmitModal({ task, onClose, onDone }) {
  const { t } = useI18n()
  const toast = useToast()
  const [note, setNote] = useState('')
  const [links, setLinks] = useState([])
  const [link, setLink] = useState('')
  const [files, setFiles] = useState([])
  const [uploading, setUploading] = useState(0)
  const [drag, setDrag] = useState(false)
  const [busy, setBusy] = useState(false)
  const fileRef = useRef(null)

  useEffect(() => {
    if (!task) return
    setNote('')
    setLinks([])
    setLink('')
    setFiles([])
  }, [task])

  const normalize = (v) => (/^https?:\/\//i.test(v) ? v : `https://${v}`)
  const addLink = () => {
    const v = link.trim()
    if (!v) return
    const url = normalize(v)
    setLinks((s) => (s.includes(url) ? s : [...s, url].slice(0, 10)))
    setLink('')
  }

  const addFiles = async (list) => {
    for (const file of list.slice(0, Math.max(0, 10 - files.length))) {
      setUploading((n) => n + 1)
      try {
        const f = await upload('/uploads/file', file)
        setFiles((s) => [...s, f])
      } catch (ex) {
        toast(`${file.name}: ${errorText(t, ex)}`, 'error')
      } finally {
        setUploading((n) => n - 1)
      }
    }
  }

  const pending = link.trim()
  const empty = !note.trim() && links.length === 0 && files.length === 0 && !pending

  const submit = async () => {
    if (empty) {
      toast(t('errors.empty_submission'), 'error')
      return
    }
    setBusy(true)
    try {
      const body = { note, links: pending ? [...links, normalize(pending)] : links, files }
      onDone(await api(`/tasks/${task.id}/submit`, { method: 'POST', body }))
      toast(t('tasks.submitted'))
      onClose()
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open={!!task}
      onClose={onClose}
      title={t('tasks.submit')}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t('common.cancel')}
          </button>
          <button type="button" className="btn btn-primary" onClick={submit} disabled={busy || uploading > 0 || empty}>
            {busy ? <Spinner /> : <Send size={15} />}
            {t('tasks.submit')}
          </button>
        </>
      }
    >
      {task && <p className="note-target">{task.title}</p>}
      <div className="form">
        <Field label={t('tasks.submitMessage')}>
          <textarea className="textarea" rows={4} maxLength={4000} value={note} onChange={(e) => setNote(e.target.value)} placeholder={t('tasks.submitPh')} />
        </Field>

        <Field as="div" label={t('tasks.links')}>
          <div className="link-add">
            <span className="input-icon">
              <Link2 size={16} />
              <input
                className="input"
                value={link}
                inputMode="url"
                onChange={(e) => setLink(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    e.preventDefault()
                    addLink()
                  }
                }}
                placeholder={t('tasks.linkPh')}
              />
            </span>
            <button type="button" className="btn btn-glass" onClick={addLink} disabled={!pending}>
              <Plus size={16} />
              {t('tasks.addLink')}
            </button>
          </div>
          {links.length > 0 && (
            <div className="sub-links">
              {links.map((l) => (
                <span key={l} className="sub-link">
                  <Link2 size={15} />
                  <span className="truncate">{linkLabel(l)}</span>
                  <button type="button" className="btn btn-ghost btn-icon btn-xs" onClick={() => setLinks((s) => s.filter((x) => x !== l))} aria-label={t('common.remove')}>
                    <X size={13} />
                  </button>
                </span>
              ))}
            </div>
          )}
        </Field>

        <Field as="div" label={t('tasks.files')} hint={t('tasks.filesHint')}>
          <button
            type="button"
            className={`dropzone ${drag ? 'drag' : ''}`}
            onClick={() => fileRef.current?.click()}
            onDragOver={(e) => {
              e.preventDefault()
              setDrag(true)
            }}
            onDragLeave={() => setDrag(false)}
            onDrop={(e) => {
              e.preventDefault()
              setDrag(false)
              addFiles(Array.from(e.dataTransfer.files || []))
            }}
          >
            {uploading > 0 ? <Spinner size={18} /> : <Paperclip size={18} />}
            <span>{t('tasks.attach')}</span>
          </button>
          <input
            ref={fileRef}
            type="file"
            multiple
            hidden
            accept={FILE_ACCEPT}
            onChange={(e) => {
              const list = Array.from(e.target.files || [])
              e.target.value = ''
              addFiles(list)
            }}
          />
          {files.length > 0 && (
            <div className="sub-files">
              {files.map((f) => (
                <span key={f.url} className="sub-file">
                  <FileIcon name={f.name} />
                  <span className="truncate">{f.name}</span>
                  <span className="meta">{fmtSize(f.size)}</span>
                  <button type="button" className="btn btn-ghost btn-icon btn-xs" onClick={() => setFiles((s) => s.filter((x) => x.url !== f.url))} aria-label={t('common.remove')}>
                    <X size={13} />
                  </button>
                </span>
              ))}
            </div>
          )}
        </Field>
      </div>
    </Modal>
  )
}

/** Mentor: see what was submitted, then approve or send back with feedback. */
function ReviewModal({ task, onClose, onDone }) {
  const { t } = useI18n()
  const toast = useToast()
  const [feedback, setFeedback] = useState('')
  const [busy, setBusy] = useState(null)

  useEffect(() => {
    if (task) setFeedback('')
  }, [task])

  const latest = task?.submissions?.[task.submissions.length - 1]

  const run = async (approved) => {
    setBusy(approved ? 'approve' : 'changes')
    try {
      onDone(await api(`/tasks/${task.id}/review`, { method: 'POST', body: { approved, feedback } }))
      toast(approved ? t('tasks.approvedToast') : t('tasks.changesToast'))
      onClose()
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setBusy(null)
    }
  }

  return (
    <Modal
      open={!!task}
      onClose={onClose}
      title={t('tasks.reviewTitle')}
      footer={
        <>
          <button type="button" className="btn btn-glass" onClick={() => run(false)} disabled={!!busy}>
            {busy === 'changes' ? <Spinner /> : <RotateCcw size={15} />}
            {t('tasks.requestChanges')}
          </button>
          <button type="button" className="btn btn-primary" onClick={() => run(true)} disabled={!!busy}>
            {busy === 'approve' ? <Spinner /> : <Check size={15} />}
            {t('tasks.approve')}
          </button>
        </>
      }
    >
      {task && (
        <div className="form">
          <div>
            <p className="note-target">{task.title}</p>
            <div className="review-from">
              <Avatar user={task.mentee} size={22} />
              {fullName(task.mentee)}
            </div>
          </div>
          {latest ? <SubmissionView s={latest} /> : <p className="notice">{t('tasks.noSubmission')}</p>}
          <Field label={t('tasks.feedbackNote')}>
            <textarea className="textarea" rows={4} maxLength={2000} value={feedback} onChange={(e) => setFeedback(e.target.value)} placeholder={t('tasks.feedbackPh')} />
          </Field>
        </div>
      )}
    </Modal>
  )
}

/** Mentor: email a reminder with a personal message to this mentee, or everyone who got the same task. */
function RemindModal({ task, onClose, onDone }) {
  const { t, lang } = useI18n()
  const toast = useToast()
  const [message, setMessage] = useState('')
  const [everyone, setEveryone] = useState(false)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!task) return
    setMessage('')
    setEveryone(false)
  }, [task])

  const send = async () => {
    setBusy(true)
    try {
      const res = await api(`/tasks/${task.id}/remind`, { method: 'POST', body: { message, everyone } })
      onDone(res.tasks)
      toast(res.sent > 1 ? t('tasks.remindedMany', { n: res.sent }) : t('tasks.remindedOne', { name: fullName(res.tasks[0].mentee) }))
      onClose()
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open={!!task}
      onClose={onClose}
      title={t('tasks.remindTitle')}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t('common.cancel')}
          </button>
          <button type="button" className="btn btn-primary" onClick={send} disabled={busy}>
            {busy ? <Spinner /> : <BellRing size={15} />}
            {t('tasks.sendReminder')}
          </button>
        </>
      }
    >
      {task && (
        <div className="form">
          <div>
            <p className="note-target">{task.title}</p>
            <p className="muted small">{everyone ? t('tasks.remindHintMany') : t('tasks.remindHint', { name: fullName(task.mentee) })}</p>
          </div>
          {task.groupSize > 1 && (
            <Field as="div" label={t('tasks.remindWho')}>
              <Segmented
                id="remind-who"
                value={everyone ? 'all' : 'one'}
                onChange={(v) => setEveryone(v === 'all')}
                options={[
                  { value: 'one', label: t('tasks.remindOnly', { name: task.mentee.firstName }) },
                  { value: 'all', label: t('tasks.remindAll', { n: task.groupSize }) },
                ]}
              />
            </Field>
          )}
          <Field label={t('tasks.remindMessage')}>
            <textarea className="textarea" rows={4} maxLength={1000} value={message} onChange={(e) => setMessage(e.target.value)} placeholder={t('tasks.remindPh')} />
          </Field>
          {task.lastReminderAt && (
            <p className="muted small row gap-6">
              <BellRing size={13} />
              {t('tasks.lastReminder', { time: timeAgo(task.lastReminderAt, lang) })}
            </p>
          )}
        </div>
      )}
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
