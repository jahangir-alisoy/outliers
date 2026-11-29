import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { motion } from 'framer-motion'
import { Activity, CalendarCheck, DoorOpen, Flame, ListChecks, Plus, Target, Trophy, Users, Zap } from 'lucide-react'
import { useAuth } from '../auth.jsx'
import { useI18n } from '../i18n.jsx'
import { api, errorText } from '../lib/api.js'
import { LEVEL_XP, levelOf, percent, whenText } from '../lib/events.js'
import { ease } from '../lib/hooks.js'
import { ACHIEVEMENT_ICONS } from '../lib/icons.js'
import EventForm from '../components/EventForm.jsx'
import { AvatarStack, StatusChip } from '../components/EventParts.jsx'
import { useToast } from '../components/Toast.jsx'
import { Empty, PageHead, Segmented, Skeletons, Spinner } from '../components/ui.jsx'

const STATUSES = ['ACTIVE', 'UPCOMING', 'ENDED']

export default function Events() {
  const { user } = useAuth()
  const { t } = useI18n()
  const toast = useToast()
  const navigate = useNavigate()
  const mentor = user.role === 'MENTOR'
  const [events, setEvents] = useState(null)
  const [tab, setTab] = useState('ACTIVE')
  const [form, setForm] = useState(false)
  const [joining, setJoining] = useState(null)

  useEffect(() => {
    api('/events')
      .then(setEvents)
      .catch((e) => {
        setEvents([])
        toast(errorText(t, e), 'error')
      })
  }, [])

  const joinable = (events || []).filter((e) => e.canJoin)
  const groups = useMemo(
    () => Object.fromEntries(STATUSES.map((s) => [s, (events || []).filter((e) => !e.canJoin && e.status === s)])),
    [events],
  )
  const joined = (events || []).filter((e) => e.me)
  const totalXp = joined.reduce((sum, e) => sum + e.me.xp, 0)
  const streak = Math.max(0, ...joined.filter((e) => e.status === 'ACTIVE').map((e) => e.me.streak))
  const list = groups[tab]

  const join = async (event) => {
    setJoining(event.id)
    try {
      await api(`/events/${event.id}/join`, { method: 'POST' })
      toast(t('events.joined'))
      navigate(`/app/events/${event.id}`)
    } catch (e) {
      toast(errorText(t, e), 'error')
      setJoining(null)
    }
  }

  const newButton = (small) => (
    <button type="button" className={`btn btn-primary ${small ? 'btn-sm' : ''}`} onClick={() => setForm(true)}>
      <Plus size={small ? 15 : 17} />
      {t('events.new')}
    </button>
  )

  return (
    <>
      <PageHead title={t('events.title')} subtitle={mentor ? t('events.subtitleMentor') : t('events.subtitleMentee')} actions={newButton(false)} />

      {joined.length > 0 && <XpSummary xp={totalXp} streak={streak} />}

      {joinable.length > 0 && (
        <section className="join-section">
          <h2 className="join-title">
            <DoorOpen size={18} />
            {t('events.openTitle')}
          </h2>
          <div className="event-grid">
            {joinable.map((e) => (
              <EventCard key={e.id} event={e} onJoin={join} joining={joining === e.id} />
            ))}
          </div>
        </section>
      )}

      <div className="toolbar">
        <Segmented
          id="event-tabs"
          value={tab}
          onChange={setTab}
          options={STATUSES.map((s) => ({ value: s, label: t(`events.status.${s}`), count: groups[s].length }))}
        />
      </div>

      {events === null ? (
        <Skeletons n={2} height={170} />
      ) : list.length === 0 ? (
        <Empty
          icon={CalendarCheck}
          title={t(`events.empty.${tab}`)}
          hint={mentor ? t('events.emptyHint') : t('events.emptyHintMentee')}
          action={newButton(true)}
        />
      ) : (
        <div className="event-grid">
          {list.map((e, i) => (
            <motion.div key={e.id} initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: i * 0.04, duration: 0.35, ease }}>
              <EventCard event={e} />
            </motion.div>
          ))}
        </div>
      )}

      <EventForm open={form} onClose={() => setForm(false)} onSaved={(saved) => navigate(`/app/events/${saved.id}`)} />
    </>
  )
}

function XpSummary({ xp, streak }) {
  const { t } = useI18n()
  const { level, into } = levelOf(xp)
  return (
    <section className="xp-summary glass">
      <div className="xp-level">
        <span className="event-icon">
          <Zap size={20} strokeWidth={1.9} />
        </span>
        <div className="xp-level-text">
          <strong>{t('events.levelN', { n: level })}</strong>
          <span className="muted small">{t('events.toNext', { n: LEVEL_XP - into, level: level + 1 })}</span>
          <div className="level-bar">
            <motion.span initial={{ width: 0 }} animate={{ width: `${percent(into, LEVEL_XP)}%` }} transition={{ duration: 0.9, ease }} />
          </div>
        </div>
      </div>
      <div className="xp-figures">
        <div className="stat stat-gold">
          <span className="stat-label">
            <Zap size={14} strokeWidth={1.9} />
            {t('events.totalXp')}
          </span>
          <strong>{xp}</strong>
        </div>
        <div className={`stat ${streak > 0 ? 'stat-flame' : ''}`}>
          <span className="stat-label">
            <Flame size={14} strokeWidth={1.9} />
            {t('events.streak')}
          </span>
          <strong>{t('events.days', { n: streak })}</strong>
        </div>
      </div>
    </section>
  )
}

function EventCard({ event: e, onJoin, joining }) {
  const { t, lang } = useI18n()
  const Icon = ACHIEVEMENT_ICONS[e.icon] || Target
  const progress = e.me ? percent(e.me.done, e.me.total) : e.progress
  return (
    <article className="event-card glass">
      <Link to={`/app/events/${e.id}`} className="event-link" aria-label={e.title} />
      <div className="event-top">
        <span className="event-icon">
          <Icon size={20} strokeWidth={1.9} />
        </span>
        <div className="event-id">
          <strong>{e.title}</strong>
          <span>{whenText(t, lang, e)}</span>
        </div>
        <StatusChip status={e.status} />
      </div>
      <div>
        <div className="progress">
          <div className="progress-fill" style={{ width: `${progress}%` }} />
        </div>
        <div className="event-figures">
          {e.me ? (
            <>
              <span className="xp-text">
                <Zap size={14} />
                {e.me.xp} XP
              </span>
              <span className={e.me.streak > 0 ? 'flame-text' : ''}>
                <Flame size={14} />
                {t('events.days', { n: e.me.streak })}
              </span>
              <span>
                <Trophy size={14} />#{e.me.rank}
              </span>
              {e.me.total > 0 && (
                <span>
                  <ListChecks size={14} />
                  {e.me.done}/{e.me.total}
                </span>
              )}
            </>
          ) : (
            <>
              {e.status === 'ACTIVE' ? (
                <span>
                  <Activity size={14} />
                  {t('events.activeToday')} {e.activeToday}/{e.participantCount}
                </span>
              ) : (
                <span>
                  <Users size={14} />
                  {e.participantCount}
                </span>
              )}
              <span>
                <Target size={14} />
                {e.progress}%
              </span>
            </>
          )}
        </div>
      </div>
      <div className="event-foot">
        <AvatarStack users={e.participants} total={e.participantCount} />
        {e.canJoin ? (
          <button type="button" className="btn btn-primary btn-sm event-join-btn" onClick={() => onJoin(e)} disabled={joining}>
            {joining ? <Spinner /> : <Plus size={15} />}
            {t('events.join')}
          </button>
        ) : (
          <span className="event-steps" title={t('events.steps')}>
            <ListChecks size={14} />
            {e.stepCount}
          </span>
        )}
      </div>
    </article>
  )
}
