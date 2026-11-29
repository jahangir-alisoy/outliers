import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import {
  Activity, ArrowLeft, BellRing, CalendarClock, CalendarX2, Check, ChevronDown, ChevronRight, Crown, Flame, ImagePlus, ListChecks, LogOut, Medal,
  MessageSquare, MessageSquarePlus, Pencil, Plus, Repeat, Send, Target, Trash2, Trophy, UserMinus, UserPlus, Users, X, Zap,
} from 'lucide-react'
import { useAuth } from '../auth.jsx'
import { useI18n } from '../i18n.jsx'
import { api, errorText, fileUrl, upload } from '../lib/api.js'
import { LEVEL_XP, levelOf, percent } from '../lib/events.js'
import { fmtDate, fullName, timeAgo } from '../lib/format.js'
import { ease } from '../lib/hooks.js'
import { ACHIEVEMENT_ICONS } from '../lib/icons.js'
import EventForm from '../components/EventForm.jsx'
import { AiCoach, AvatarStack, StatusChip } from '../components/EventParts.jsx'
import MenteePicker from '../components/MenteePicker.jsx'
import { Attachments, Linkify } from '../components/Media.jsx'
import Modal from '../components/Modal.jsx'
import { useToast } from '../components/Toast.jsx'
import { AutoTextarea, Avatar, Confirm, Empty, Field, MoreMenu, Segmented, Skeletons, Spinner, UserName } from '../components/ui.jsx'

const PAGE_SIZE = 30
const MAX_PHOTOS = 4
const MAX_PHOTO_MB = 20
const PHOTO_ACCEPT = 'image/png,image/jpeg,image/webp,image/gif'
const POP_MS = 1300

export default function EventDetail() {
  const { id } = useParams()
  const { user } = useAuth()
  const { t, lang } = useI18n()
  const toast = useToast()
  const navigate = useNavigate()
  const [event, setEvent] = useState(null)
  const [failed, setFailed] = useState(false)
  const [tab, setTab] = useState('steps')
  const [editing, setEditing] = useState(false)
  const [reminding, setReminding] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const [adding, setAdding] = useState(false)
  const [leaving, setLeaving] = useState(false)
  const [joining, setJoining] = useState(false)
  const [pending, setPending] = useState(null)
  const [pop, setPop] = useState(null)

  const load = useCallback(
    () =>
      api(`/events/${id}`)
        .then((e) => {
          setEvent(e)
          setFailed(false)
        })
        .catch(() => setFailed(true)),
    [id],
  )

  useEffect(() => {
    setEvent(null)
    setTab('steps')
    load()
  }, [load])

  const toggle = async (step) => {
    if (pending) return
    setPending(step.id)
    try {
      const next = await api(`/events/${id}/steps/${step.id}/toggle`, { method: 'POST' })
      const gained = (next.me?.xp ?? 0) - (event.me?.xp ?? 0)
      setEvent(next)
      if (gained > 0) {
        const key = Date.now()
        setPop({ id: step.id, n: gained, key })
        setTimeout(() => setPop((p) => (p?.key === key ? null : p)), POP_MS)
      }
      if (next.me?.completed && !event.me?.completed) toast(t('events.finished'))
    } catch (e) {
      toast(errorText(t, e), 'error')
    } finally {
      setPending(null)
    }
  }

  const join = async () => {
    setJoining(true)
    try {
      setEvent(await api(`/events/${id}/join`, { method: 'POST' }))
      toast(t('events.joined'))
    } catch (e) {
      toast(errorText(t, e), 'error')
    } finally {
      setJoining(false)
    }
  }

  const leave = async () => {
    try {
      await api(`/events/${id}/participants/${user.id}`, { method: 'DELETE' })
      toast(t('events.left'))
      navigate('/app/events')
    } catch (e) {
      toast(errorText(t, e), 'error')
      throw e
    }
  }

  const remove = async () => {
    try {
      await api(`/events/${id}`, { method: 'DELETE' })
      toast(t('events.deleted'))
      navigate('/app/events')
    } catch (e) {
      toast(errorText(t, e), 'error')
      throw e
    }
  }

  const back = (
    <Link to="/app/events" className="back-link">
      <ArrowLeft size={16} />
      {t('events.title')}
    </Link>
  )

  if (failed) {
    return (
      <>
        {back}
        <Empty icon={CalendarX2} title={t('errors.not_found')} />
      </>
    )
  }
  if (!event) {
    return (
      <>
        {back}
        <Skeletons n={3} height={150} />
      </>
    )
  }

  const Icon = ACHIEVEMENT_ICONS[event.icon] || Target
  const active = event.status === 'ACTIVE'
  const range = event.endDate
    ? `${fmtDate(event.startDate, lang)} – ${fmtDate(event.endDate, lang)}`
    : `${fmtDate(event.startDate, lang)} · ${t('events.ongoing')}`
  const owner = event.owner.id === user.id
  const menu = [
    ...(event.canManage ? [{ icon: Pencil, label: t('common.edit'), onClick: () => setEditing(true) }] : []),
    ...(event.participant && !owner ? [{ icon: LogOut, label: t('events.leave'), danger: true, onClick: () => setLeaving(true) }] : []),
    ...(owner ? [{ icon: Trash2, label: t('common.delete'), danger: true, onClick: () => setDeleting(true) }] : []),
  ]
  const hasActions = event.canManage || menu.length > 0

  return (
    <>
      {back}
      <section className="event-hero glass">
        <div className={`event-head ${hasActions ? 'has-actions' : ''}`}>
          <span className="event-icon lg">
            <Icon size={26} strokeWidth={1.8} />
          </span>
          <div className="event-title">
            <h1>{event.title}</h1>
            <div className="event-meta">
              <StatusChip status={event.status} />
              <span className="chip">
                <CalendarClock size={13} />
                {range}
              </span>
              <Link to={`/app/u/${event.owner.id}`} className="chip chip-person chip-link-soft">
                <Avatar user={event.owner} size={18} />
                <span className="truncate">{owner ? t('events.you') : fullName(event.owner)}</span>
              </Link>
            </div>
          </div>
          {hasActions && (
            <div className="event-actions">
              {event.canManage && (
                <button type="button" className="btn btn-glass btn-sm" onClick={() => setAdding(true)} title={t('events.addPeople')}>
                  <UserPlus size={15} />
                  <span className="hide-xs">{t('events.addPeople')}</span>
                </button>
              )}
              {event.canManage && active && (
                <button type="button" className="btn btn-glass btn-sm" onClick={() => setReminding(true)} title={t('events.remind')}>
                  <BellRing size={15} />
                  <span className="hide-xs">{t('events.remind')}</span>
                </button>
              )}
              {menu.length > 0 && <MoreMenu items={menu} label={t('common.more')} />}
            </div>
          )}
        </div>
        {event.description && <p className="event-desc">{event.description}</p>}
        {event.canJoin && (
          <div className="event-join">
            <p>{t('events.joinHint')}</p>
            <button type="button" className="btn btn-primary" onClick={join} disabled={joining}>
              {joining ? <Spinner /> : <Plus size={16} />}
              {t('events.joinEvent')}
            </button>
          </div>
        )}
        {event.me ? <MyStats event={event} /> : <TeamStats event={event} />}
        {event.me?.completed && (
          <div className="event-done">
            <Trophy size={18} />
            {t('events.finished')}
          </div>
        )}
        {!active && (
          <p className="event-note">
            {event.status === 'UPCOMING'
              ? t('events.startsOn', { date: fmtDate(event.startDate, lang, { day: 'numeric', month: 'long' }) })
              : t('events.isOver')}
          </p>
        )}
      </section>

      <AiCoach />

      <div className="toolbar">
        <Segmented
          id="event-detail-tabs"
          value={tab}
          onChange={setTab}
          options={[
            { value: 'steps', label: t('events.tabs.steps') },
            { value: 'updates', label: t('events.tabs.updates') },
            { value: 'leaderboard', label: t('events.tabs.leaderboard') },
          ]}
        />
      </div>

      {tab === 'steps' && <Steps event={event} pending={pending} pop={pop} onToggle={toggle} onUpdate={() => setTab('updates')} />}
      {tab === 'updates' && <Updates event={event} onChange={load} />}
      {tab === 'leaderboard' && <Leaderboard event={event} onChange={load} />}

      <EventForm open={editing} event={event} onClose={() => setEditing(false)} onSaved={setEvent} />
      <RemindForm open={reminding} event={event} onClose={() => setReminding(false)} />
      <AddPeople open={adding} event={event} onClose={() => setAdding(false)} onSaved={setEvent} />
      <Confirm
        open={leaving}
        onClose={() => setLeaving(false)}
        onConfirm={leave}
        title={t('events.leaveTitle')}
        text={t('events.leaveText')}
        confirmLabel={t('events.leave')}
      />
      <Confirm open={deleting} onClose={() => setDeleting(false)} onConfirm={remove} title={t('events.deleteTitle')} text={t('events.deleteText')} />
    </>
  )
}

function Stat({ icon: Icon, label, value, note, tone, children }) {
  return (
    <div className={`stat ${tone ? `stat-${tone}` : ''}`}>
      <span className="stat-label">
        <Icon size={14} strokeWidth={1.9} />
        {label}
      </span>
      <strong>{value}</strong>
      {note && <small>{note}</small>}
      {children}
    </div>
  )
}

function MyStats({ event }) {
  const { t } = useI18n()
  const me = event.me
  const { level, into } = levelOf(me.xp)
  return (
    <div className="event-stats">
      <Stat icon={Zap} label={t('events.xp')} value={me.xp} note={t('events.levelN', { n: level })} tone="gold">
        <div className="level-bar" title={t('events.toNext', { n: LEVEL_XP - into, level: level + 1 })}>
          <motion.span initial={{ width: 0 }} animate={{ width: `${percent(into, LEVEL_XP)}%` }} transition={{ duration: 0.8, ease }} />
        </div>
      </Stat>
      <Stat icon={Flame} label={t('events.streak')} value={t('events.days', { n: me.streak })} note={t('events.best', { n: me.bestStreak })} tone={me.streak > 0 ? 'flame' : ''} />
      <Stat icon={Trophy} label={t('events.rank')} value={`#${me.rank}`} note={t('events.ofN', { n: event.leaderboard.length })} />
      <Stat icon={ListChecks} label={t('events.progress')} value={`${me.done}/${me.total}`} note={`${percent(me.done, me.total)}%`} />
    </div>
  )
}

function TeamStats({ event }) {
  const { t } = useI18n()
  const board = event.leaderboard
  return (
    <div className="event-stats">
      <Stat icon={Users} label={t('events.participants')} value={board.length} />
      <Stat icon={Activity} label={t('events.activeToday')} value={`${board.filter((e) => e.activeToday).length}/${board.length}`} />
      <Stat icon={Target} label={t('events.avgProgress')} value={`${event.progress}%`} />
      <Stat icon={Zap} label={t('events.totalXp')} value={board.reduce((sum, e) => sum + e.xp, 0)} tone="gold" />
    </div>
  )
}

function Steps({ event, pending, pop, onToggle, onUpdate }) {
  const { t } = useI18n()
  const active = event.status === 'ACTIVE'
  const total = event.leaderboard.length
  return (
    <div className="steps">
      {event.steps.length === 0 && <Empty compact icon={ListChecks} title={t('events.noSteps')} />}
      {event.steps.map((s, i) => (
        <div key={s.id} className={`step glass ${s.done ? 'done' : ''}`}>
          {event.participant ? (
            <button
              type="button"
              className="step-check"
              onClick={() => onToggle(s)}
              disabled={!active || pending === s.id}
              aria-pressed={s.done}
              aria-label={s.title}
            >
              {pending === s.id ? <Spinner size={14} /> : <Check size={16} strokeWidth={3} />}
            </button>
          ) : (
            <span className="step-num">{i + 1}</span>
          )}
          <div className="step-body">
            <strong>{s.title}</strong>
            {s.description && <p>{s.description}</p>}
            <div className="step-meta">
              <span className="chip">
                {s.kind === 'DAILY' ? <Repeat size={12} /> : <Target size={12} />}
                {s.kind === 'DAILY' ? t('events.daily') : t('events.once')}
              </span>
              <span className="chip chip-gold">+{s.xp} XP</span>
              {total > 0 && (
                <span className="muted small">{t(s.kind === 'DAILY' ? 'events.doneToday' : 'events.doneBy', { n: s.doneCount, total })}</span>
              )}
            </div>
          </div>
          <AnimatePresence>
            {pop?.id === s.id && (
              <motion.span
                key={pop.key}
                className="xp-pop"
                initial={{ opacity: 0, y: 8, scale: 0.85 }}
                animate={{ opacity: 1, y: -6, scale: 1 }}
                exit={{ opacity: 0, y: -20 }}
                transition={{ duration: 0.45, ease }}
              >
                {t('events.gained', { n: pop.n })}
              </motion.span>
            )}
          </AnimatePresence>
        </div>
      ))}
      {(event.participant || event.canManage) && (
        <button type="button" className={`step step-link glass ${event.me?.postedToday ? 'done' : ''}`} onClick={onUpdate}>
          <span className="step-check" aria-hidden="true">
            {event.me?.postedToday ? <Check size={16} strokeWidth={3} /> : <MessageSquarePlus size={15} />}
          </span>
          <span className="step-body">
            <strong>{t('events.dailyUpdate')}</strong>
            <p>{t('events.dailyUpdateHint')}</p>
            <span className="step-meta">
              <span className="chip">
                <Repeat size={12} />
                {t('events.daily')}
              </span>
              <span className="chip chip-gold">+{event.updateXp} XP</span>
            </span>
          </span>
          <ChevronRight size={18} className="step-go" />
        </button>
      )}
    </div>
  )
}

function Updates({ event, onChange }) {
  const { t } = useI18n()
  const toast = useToast()
  const [items, setItems] = useState(null)
  const [more, setMore] = useState(false)
  const [loadingMore, setLoadingMore] = useState(false)
  const [confirm, setConfirm] = useState(null)

  useEffect(() => {
    api(`/events/${event.id}/updates`)
      .then((list) => {
        setItems(list)
        setMore(list.length === PAGE_SIZE)
      })
      .catch(() => setItems([]))
  }, [event.id])

  const loadMore = async () => {
    setLoadingMore(true)
    try {
      const list = await api(`/events/${event.id}/updates?before=${items[items.length - 1].id}`)
      setItems((s) => [...s, ...list])
      setMore(list.length === PAGE_SIZE)
    } catch (e) {
      toast(errorText(t, e), 'error')
    } finally {
      setLoadingMore(false)
    }
  }

  const remove = async (update) => {
    try {
      await api(`/events/${event.id}/updates/${update.id}`, { method: 'DELETE' })
      setItems((s) => s.filter((x) => x.id !== update.id))
      onChange()
    } catch (e) {
      toast(errorText(t, e), 'error')
      throw e
    }
  }

  return (
    <div className="stack">
      {(event.participant || event.canManage) && (
        <UpdateComposer
          event={event}
          onPosted={(u) => {
            setItems((s) => [u, ...(s || [])])
            onChange()
          }}
        />
      )}
      {items === null ? (
        <Skeletons n={2} height={96} />
      ) : items.length === 0 ? (
        <Empty compact icon={MessageSquare} title={t('events.noUpdates')} hint={t('events.noUpdatesHint')} />
      ) : (
        items.map((u) => <UpdateCard key={u.id} update={u} onDelete={() => setConfirm(u)} />)
      )}
      {more && (
        <button type="button" className="btn btn-glass w-full" onClick={loadMore} disabled={loadingMore}>
          {loadingMore ? <Spinner /> : t('common.loadMore')}
        </button>
      )}
      <Confirm open={!!confirm} onClose={() => setConfirm(null)} onConfirm={() => remove(confirm)} title={t('events.deleteUpdate')} />
    </div>
  )
}

function UpdateComposer({ event, onPosted }) {
  const { t } = useI18n()
  const { user } = useAuth()
  const toast = useToast()
  const [text, setText] = useState('')
  const [files, setFiles] = useState([])
  const [uploading, setUploading] = useState(0)
  const [busy, setBusy] = useState(false)
  const input = useRef(null)
  const earns = event.participant && event.status === 'ACTIVE' && !event.me?.postedToday
  const empty = !text.trim() && files.length === 0

  const addPhotos = async (e) => {
    const list = [...(e.target.files || [])]
    e.target.value = ''
    const room = MAX_PHOTOS - files.length - uploading
    if (list.length > room) toast(t('events.maxPhotos', { n: MAX_PHOTOS }), 'error')
    for (const file of list.slice(0, Math.max(0, room))) {
      if (file.size > MAX_PHOTO_MB * 1024 * 1024) {
        toast(`${file.name}: ${t('errors.file_too_large')}`, 'error')
        continue
      }
      setUploading((n) => n + 1)
      try {
        const uploaded = await upload('/uploads/file', file)
        setFiles((s) => [...s, uploaded])
      } catch (ex) {
        toast(`${file.name}: ${errorText(t, ex)}`, 'error')
      } finally {
        setUploading((n) => n - 1)
      }
    }
  }

  const submit = async () => {
    if (empty || uploading > 0) return
    setBusy(true)
    try {
      const posted = await api(`/events/${event.id}/updates`, {
        method: 'POST',
        body: { content: text, files: files.map(({ url, name, size }) => ({ url, name, size })) },
      })
      setText('')
      setFiles([])
      toast(earns ? `${t('events.posted')} · ${t('events.gained', { n: event.updateXp })}` : t('events.posted'))
      onPosted(posted)
    } catch (e) {
      toast(errorText(t, e), 'error')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="composer glass">
      <div className="composer-main">
        <Avatar user={user} size={40} />
        <AutoTextarea className="composer-input" value={text} onChange={setText} placeholder={t('events.updatePh')} maxLength={2000} minRows={2} />
      </div>
      {(files.length > 0 || uploading > 0) && (
        <div className="composer-attach">
          <div className="thumbs">
            {files.map((f) => (
              <div key={f.url} className="thumb">
                <img src={fileUrl(f.url)} alt="" />
                <button type="button" className="thumb-x" onClick={() => setFiles((s) => s.filter((x) => x.url !== f.url))} aria-label={t('common.remove')}>
                  <X size={13} />
                </button>
              </div>
            ))}
            {Array.from({ length: uploading }, (_, i) => (
              <div key={`busy-${i}`} className="thumb thumb-busy">
                <Spinner />
              </div>
            ))}
          </div>
        </div>
      )}
      <div className="composer-bar">
        <div className="composer-tools">
          <button type="button" className="btn btn-ghost btn-icon btn-sm" onClick={() => input.current?.click()} title={t('events.addPhoto')} aria-label={t('events.addPhoto')}>
            <ImagePlus size={18} />
          </button>
          <input ref={input} type="file" accept={PHOTO_ACCEPT} multiple hidden onChange={addPhotos} />
          {earns && (
            <span className="chip chip-gold">
              <Zap size={12} />+{event.updateXp} XP
            </span>
          )}
        </div>
        <button type="button" className="btn btn-primary btn-sm" onClick={submit} disabled={busy || uploading > 0 || empty}>
          {busy ? <Spinner /> : <Send size={15} />}
          <span>{t('events.post')}</span>
        </button>
      </div>
    </div>
  )
}

function UpdateCard({ update: u, onDelete }) {
  const { t, lang } = useI18n()
  return (
    <article className="update glass">
      <header className="update-head">
        <Link to={`/app/u/${u.author.id}`} className="update-avatar">
          <Avatar user={u.author} size={38} />
        </Link>
        <div className="update-who">
          <UserName user={u.author} />
          <span>{timeAgo(u.createdAt, lang)}</span>
        </div>
        {u.author.role === 'MENTOR' && <span className="chip chip-gold">{t('roles.MENTOR')}</span>}
        {u.canDelete && (
          <button type="button" className="btn btn-ghost btn-icon btn-sm" onClick={onDelete} aria-label={t('common.delete')} title={t('common.delete')}>
            <Trash2 size={16} />
          </button>
        )}
      </header>
      {u.content && (
        <p className="update-body">
          <Linkify text={u.content} />
        </p>
      )}
      <Attachments files={u.files} />
    </article>
  )
}

function Leaderboard({ event, onChange }) {
  const { t, lang } = useI18n()
  const { user } = useAuth()
  const toast = useToast()
  const [open, setOpen] = useState(null)
  const [removing, setRemoving] = useState(null)

  const remove = async () => {
    try {
      await api(`/events/${event.id}/participants/${removing.id}`, { method: 'DELETE' })
      toast(t('events.removed'))
      setOpen(null)
      onChange()
    } catch (e) {
      toast(errorText(t, e), 'error')
      throw e
    }
  }

  if (event.leaderboard.length === 0) return <Empty compact icon={Trophy} title={t('events.noParticipants')} />
  return (
    <div className="board glass">
      {event.leaderboard.map((e) => {
        const mine = e.user.id === user.id
        const expanded = open === e.user.id
        return (
          <motion.div layout="position" key={e.user.id} className={`board-row ${mine ? 'me' : ''}`}>
            <button
              type="button"
              className="board-main"
              onClick={() => event.canManage && setOpen(expanded ? null : e.user.id)}
              aria-expanded={event.canManage ? expanded : undefined}
              disabled={!event.canManage}
            >
              <span className={`board-rank rank-${e.rank}`}>
                {e.rank === 1 ? <Crown size={18} strokeWidth={2} /> : e.rank <= 3 ? <Medal size={17} strokeWidth={2} /> : e.rank}
              </span>
              <Avatar user={e.user} size={38} />
              <span className="board-name">
                <span className="board-title">
                  <UserName user={e.user} />
                  {mine && <span className="chip chip-gold">{t('events.you')}</span>}
                  {e.completed && (
                    <span className="chip chip-ok">
                      <Check size={12} strokeWidth={3} />
                      <span className="hide-xs">{t('events.completed')}</span>
                    </span>
                  )}
                </span>
                {e.total > 0 && (
                  <span className="board-progress">
                    <span className="progress">
                      <span className="progress-fill" style={{ width: `${percent(e.done, e.total)}%` }} />
                    </span>
                    <small>
                      {e.done}/{e.total}
                    </small>
                  </span>
                )}
              </span>
              <span className={`board-streak ${e.streak > 0 ? 'on' : ''}`} title={t('events.streak')}>
                <Flame size={15} />
                {e.streak}
              </span>
              <span className="board-xp">
                {e.xp}
                <small>XP</small>
              </span>
              {event.canManage && <ChevronDown size={16} className={`board-caret ${expanded ? 'open' : ''}`} />}
            </button>
            <AnimatePresence initial={false}>
              {expanded && (
                <motion.div
                  className="board-detail"
                  initial={{ height: 0, opacity: 0 }}
                  animate={{ height: 'auto', opacity: 1 }}
                  exit={{ height: 0, opacity: 0 }}
                  transition={{ duration: 0.25, ease }}
                >
                  <p className="muted small">
                    {e.lastActiveOn ? t('events.lastActive', { date: fmtDate(e.lastActiveOn, lang) }) : t('events.notStarted')}
                    {' · '}
                    {t('events.best', { n: e.bestStreak })}
                  </p>
                  <ul className="board-steps">
                    {event.steps.map((s) => {
                      const count = e.completions[s.id] || 0
                      const done = s.kind === 'DAILY' ? e.doneToday.includes(s.id) : count > 0
                      return (
                        <li key={s.id} className={done ? 'done' : ''}>
                          <span className="mini-check">{done && <Check size={11} strokeWidth={3} />}</span>
                          <span className="truncate">{s.title}</span>
                          {s.kind === 'DAILY' && <span className="muted small">{t('events.days', { n: count })}</span>}
                        </li>
                      )
                    })}
                  </ul>
                  {e.user.id !== event.owner.id && (
                    <button type="button" className="btn btn-ghost btn-sm btn-danger-ghost board-remove" onClick={() => setRemoving(e.user)}>
                      <UserMinus size={15} />
                      {t('events.remove')}
                    </button>
                  )}
                </motion.div>
              )}
            </AnimatePresence>
          </motion.div>
        )
      })}
      <Confirm
        open={!!removing}
        onClose={() => setRemoving(null)}
        onConfirm={remove}
        title={t('events.removeTitle', { name: fullName(removing) })}
        text={t('events.removeText')}
        confirmLabel={t('common.remove')}
      />
    </div>
  )
}

function AddPeople({ open, event, onClose, onSaved }) {
  const { t } = useI18n()
  const { user } = useAuth()
  const toast = useToast()
  const [people, setPeople] = useState(null)
  const [groups, setGroups] = useState([])
  const [selected, setSelected] = useState([])
  const [busy, setBusy] = useState(false)
  const mentor = user.role === 'MENTOR'

  useEffect(() => {
    if (!open) return
    setSelected([])
    api('/connections')
      .then((c) => setPeople(c.active.map((x) => x.user).filter((u) => u.role === 'MENTEE')))
      .catch(() => setPeople([]))
    if (mentor) {
      api('/groups')
        .then(setGroups)
        .catch(() => setGroups([]))
    }
  }, [open, mentor])

  const taken = new Set([event.owner.id, ...event.leaderboard.map((e) => e.user.id)])
  const candidates = (people || []).filter((p) => !taken.has(p.id))

  const add = async () => {
    setBusy(true)
    try {
      onSaved(await api(`/events/${event.id}/participants`, { method: 'POST', body: { userIds: selected } }))
      toast(t('events.added'))
      onClose()
    } catch (e) {
      toast(errorText(t, e), 'error')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={t('events.addPeople')}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t('common.cancel')}
          </button>
          <button type="button" className="btn btn-primary" onClick={add} disabled={busy || selected.length === 0}>
            {busy ? <Spinner /> : <UserPlus size={15} />}
            {t('events.add')}
          </button>
        </>
      }
    >
      {people === null ? (
        <Skeletons n={2} height={56} />
      ) : candidates.length === 0 ? (
        <p className="muted small">{t('events.nobodyToAdd')}</p>
      ) : (
        <div className="form">
          <p className="muted small">{t('events.addHint')}</p>
          <MenteePicker mentees={candidates} groups={groups} selected={selected} onChange={setSelected} />
        </div>
      )}
    </Modal>
  )
}

function RemindForm({ open, event, onClose }) {
  const { t } = useI18n()
  const { user } = useAuth()
  const toast = useToast()
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const idle = event.leaderboard.filter((e) => !e.activeToday && e.user.id !== user.id).map((e) => e.user)

  useEffect(() => {
    if (open) setMessage('')
  }, [open])

  const send = async () => {
    setBusy(true)
    try {
      const result = await api(`/events/${event.id}/remind`, { method: 'POST', body: { message } })
      toast(t('events.remindSent', { n: result.sent }))
      onClose()
    } catch (e) {
      toast(e.code === 'nothing_to_remind' ? t('events.everyoneActive') : errorText(t, e), 'error')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={t('events.remindTitle')}
      size="sm"
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t('common.cancel')}
          </button>
          <button type="button" className="btn btn-primary" onClick={send} disabled={busy || idle.length === 0}>
            {busy ? <Spinner /> : <BellRing size={15} />}
            {t('tasks.sendReminder')}
          </button>
        </>
      }
    >
      <div className="form">
        <p className="muted small">{t('events.remindHint')}</p>
        {idle.length > 0 ? <AvatarStack users={idle.slice(0, 8)} total={idle.length} size={32} /> : <p className="small">{t('events.everyoneActive')}</p>}
        <Field label={t('tasks.remindMessage')}>
          <textarea className="textarea" rows={3} maxLength={1000} value={message} onChange={(e) => setMessage(e.target.value)} placeholder={t('events.remindPh')} />
        </Field>
      </div>
    </Modal>
  )
}
