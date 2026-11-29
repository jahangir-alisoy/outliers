import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { Link, NavLink, useOutletContext, useParams } from 'react-router-dom'
import { motion } from 'framer-motion'
import { Check, CheckCheck, ChevronLeft, Clock, MessagesSquare, Send, UserPlus } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { api, errorText } from '../lib/api.js'
import { dayKey, fmtDate, fmtTime, fullName, timeAgo } from '../lib/format.js'
import { useLive } from '../lib/live.js'
import { useToast } from '../components/Toast.jsx'
import { AutoTextarea, Avatar, Empty, Spinner, UserName } from '../components/ui.jsx'

const TYPING_MS = 4000
const TYPING_PING_MS = 2500

export default function Chat() {
  const { id } = useParams()
  const otherId = id ? Number(id) : null
  const { t, lang } = useI18n()
  const { user } = useAuth()
  const { reloadSummary } = useOutletContext()
  const [convos, setConvos] = useState(null)
  const [contacts, setContacts] = useState([])

  const loadConvos = useCallback(() => {
    api('/chat')
      .then(setConvos)
      .catch(() => setConvos((c) => c || []))
  }, [])

  useEffect(() => {
    loadConvos()
    api('/connections')
      .then((c) => setContacts(c.active.map((x) => x.user)))
      .catch(() => {})
  }, [loadConvos])

  useLive('message', loadConvos)
  useLive('read', loadConvos)
  useLive('open', loadConvos)

  const onActivity = useCallback(() => {
    loadConvos()
    reloadSummary()
  }, [loadConvos, reloadSummary])

  const withConvo = new Set((convos || []).map((c) => c.user.id))
  const fresh = contacts.filter((c) => !withConvo.has(c.id))

  return (
    <div className={`chat ${otherId ? 'has-thread' : ''}`}>
      <aside className="chat-list glass">
        <div className="chat-list-head">
          <h2>{t('chat.title')}</h2>
        </div>
        <div className="chat-items">
          {convos === null && (
            <div className="stack pad-6">
              {[0, 1, 2].map((i) => (
                <div key={i} className="skeleton" style={{ height: 58 }} />
              ))}
            </div>
          )}
          {convos?.map((c) => (
            <NavLink key={c.user.id} to={`/app/chat/${c.user.id}`} className={({ isActive }) => `chat-item ${isActive ? 'active' : ''}`}>
              <Avatar user={c.user} size={42} />
              <span className="chat-item-text">
                <span className="chat-item-top">
                  <UserName user={c.user} />
                  <span className="meta">{timeAgo(c.last.createdAt, lang)}</span>
                </span>
                <span className={`chat-preview ${c.unread ? 'unread' : ''}`}>
                  <span className="truncate">
                    {c.last.senderId === user.id ? `${t('chat.you')}: ` : ''}
                    {c.last.content}
                  </span>
                  {c.unread > 0 && <span className="badge">{c.unread}</span>}
                </span>
              </span>
            </NavLink>
          ))}
          {fresh.length > 0 && (
            <>
              <div className="section-label pad-x">{t('chat.startWith')}</div>
              {fresh.map((u) => (
                <NavLink key={u.id} to={`/app/chat/${u.id}`} className={({ isActive }) => `chat-item ${isActive ? 'active' : ''}`}>
                  <Avatar user={u} size={42} />
                  <span className="chat-item-text">
                    <UserName user={u} />
                    <span className="chat-preview">{t(`roles.${u.role}`)}</span>
                  </span>
                </NavLink>
              ))}
            </>
          )}
          {convos?.length === 0 && fresh.length === 0 && (
            <Empty
              compact
              icon={MessagesSquare}
              title={t('chat.empty')}
              hint={t('chat.emptyHint')}
              action={
                <Link to="/app/people" className="btn btn-primary btn-sm">
                  {t('nav.people')}
                </Link>
              }
            />
          )}
        </div>
      </aside>

      <section className="chat-thread glass">
        {otherId ? (
          <Thread key={otherId} otherId={otherId} onActivity={onActivity} />
        ) : (
          <div className="thread-empty">
            <Empty icon={MessagesSquare} title={t('chat.select')} hint={t('chat.selectHint')} />
          </div>
        )}
      </section>
    </div>
  )
}

function Thread({ otherId, onActivity }) {
  const { t, lang } = useI18n()
  const { user } = useAuth()
  const toast = useToast()
  const [other, setOther] = useState(null)
  const [msgs, setMsgs] = useState(null)
  const [text, setText] = useState('')
  const [sending, setSending] = useState(false)
  const [typing, setTyping] = useState(false)
  const bodyRef = useRef(null)
  const lastId = useRef(0)
  const first = useRef(true)
  const typingTimer = useRef(null)
  const typedAt = useRef(0)

  const merge = useCallback((list) => {
    if (!list.length) return
    setMsgs((s) => {
      const seen = new Set((s || []).map((m) => m.id))
      return [...(s || []), ...list.filter((m) => !seen.has(m.id))]
    })
    lastId.current = Math.max(lastId.current, list[list.length - 1].id)
  }, [])

  useEffect(() => {
    api(`/users/${otherId}`).then(setOther).catch(() => {})
    api(`/chat/${otherId}`)
      .then((list) => {
        setMsgs(list)
        lastId.current = list.length ? list[list.length - 1].id : 0
        onActivity()
      })
      .catch(() => setMsgs([]))
  }, [otherId])

  const refresh = useCallback(() => {
    api(`/chat/${otherId}?after=${lastId.current}`)
      .then((list) => {
        if (list.length) {
          merge(list)
          onActivity()
        }
      })
      .catch(() => {})
  }, [otherId, merge, onActivity])

  useEffect(() => () => clearTimeout(typingTimer.current), [])

  useLive('message', (m) => {
    if (!m || msgs === null) return
    if (m.senderId === otherId) {
      setTyping(false)
      refresh()
    } else if (m.recipientId === otherId) {
      merge([m])
    }
  })

  useLive('open', () => {
    if (msgs !== null) refresh()
  })

  useLive('typing', (e) => {
    if (e?.userId !== otherId) return
    setTyping(true)
    clearTimeout(typingTimer.current)
    typingTimer.current = setTimeout(() => setTyping(false), TYPING_MS)
  })

  useLive('read', (e) => {
    if (e?.userId !== otherId) return
    setMsgs((s) => s?.map((m) => (m.recipientId === otherId && !m.readAt ? { ...m, readAt: e.readAt } : m)) ?? s)
  })

  const changeText = (value) => {
    setText(value)
    const now = Date.now()
    if (value.trim() && now - typedAt.current > TYPING_PING_MS) {
      typedAt.current = now
      api(`/chat/${otherId}/typing`, { method: 'POST' }).catch(() => {})
    }
  }

  useLayoutEffect(() => {
    const el = bodyRef.current
    if (!el || !msgs) return
    el.scrollTo({ top: el.scrollHeight, behavior: first.current ? 'auto' : 'smooth' })
    first.current = false
  }, [msgs?.length, typing])

  const send = async () => {
    const content = text.trim()
    if (!content || sending) return
    setText('')
    typedAt.current = 0
    setSending(true)
    try {
      merge([await api(`/chat/${otherId}`, { method: 'POST', body: { content } })])
      onActivity()
    } catch (e) {
      setText(content)
      toast(errorText(t, e), 'error')
    } finally {
      setSending(false)
    }
  }

  const last = msgs?.[msgs.length - 1]
  const seenId = last && last.senderId === user.id && last.readAt ? last.id : null

  const dayLabel = (d) => {
    const key = dayKey(d)
    if (key === dayKey(new Date())) return t('chat.today')
    if (key === dayKey(Date.now() - 86400000)) return t('chat.yesterday')
    return fmtDate(d, lang, { day: 'numeric', month: 'long' })
  }

  return (
    <>
      <header className="thread-head">
        <Link to="/app/chat" className="btn btn-ghost btn-icon only-mobile" aria-label={t('common.back')}>
          <ChevronLeft size={20} />
        </Link>
        {other && (
          <Link to={`/app/u/${other.id}`} className="thread-who">
            <Avatar user={other} size={38} />
            <span className="thread-who-text">
              <UserName user={other} />
              <span className="meta">{t(`roles.${other.role}`)}</span>
            </span>
          </Link>
        )}
      </header>

      <div className="thread-body" ref={bodyRef}>
        {msgs === null && (
          <div className="thread-loading">
            <Spinner size={20} />
          </div>
        )}
        {msgs?.length === 0 && <p className="thread-hint">{t('chat.noMessages')}</p>}
        {msgs?.map((m, i) => {
          const mine = m.senderId === user.id
          const prev = msgs[i - 1]
          const next = msgs[i + 1]
          const newDay = !prev || dayKey(prev.createdAt) !== dayKey(m.createdAt)
          const groupedPrev = prev && !newDay && prev.senderId === m.senderId
          const groupedNext = next && next.senderId === m.senderId && dayKey(next.createdAt) === dayKey(m.createdAt)
          return (
            <div key={m.id} className="msg-wrap">
              {newDay && <div className="day-sep"><span>{dayLabel(m.createdAt)}</span></div>}
              <motion.div
                className={`msg ${mine ? 'mine' : 'theirs'} ${groupedPrev ? 'gp' : ''} ${groupedNext ? 'gn' : ''}`}
                initial={{ opacity: 0, y: 8, scale: 0.98 }}
                animate={{ opacity: 1, y: 0, scale: 1 }}
                transition={{ type: 'spring', stiffness: 520, damping: 34 }}
              >
                <span className="msg-text">{m.content}</span>
                <span className="msg-time">{fmtTime(m.createdAt, lang)}</span>
              </motion.div>
              {m.id === seenId && (
                <span className="msg-seen">
                  <CheckCheck size={13} />
                  {t('chat.seen')}
                </span>
              )}
            </div>
          )
        })}
        {typing && other && (
          <motion.div
            className="typing"
            role="status"
            aria-label={t('chat.typing', { name: other.firstName })}
            initial={{ opacity: 0, y: 6 }}
            animate={{ opacity: 1, y: 0 }}
          >
            <span />
            <span />
            <span />
          </motion.div>
        )}
      </div>

      {other && other.connection !== 'ACTIVE' ? (
        <ConnectFirst other={other} onChange={setOther} />
      ) : (
      <form
        className="thread-input"
        onSubmit={(e) => {
          e.preventDefault()
          send()
        }}
      >
        <AutoTextarea
          className="chat-input"
          value={text}
          onChange={changeText}
          onSubmit={send}
          placeholder={t('chat.placeholder')}
          maxLength={4000}
          maxHeight={140}
        />
        <button type="submit" className="btn btn-primary btn-icon send-btn" disabled={!text.trim()} aria-label={t('common.send')}>
          <Send size={18} />
        </button>
      </form>
      )}
    </>
  )
}

function ConnectFirst({ other, onChange }) {
  const { t } = useI18n()
  const toast = useToast()
  const [busy, setBusy] = useState(false)

  const act = async () => {
    setBusy(true)
    try {
      if (other.connection === 'PENDING_IN') await api(`/connections/${other.connectionId}/accept`, { method: 'POST' })
      else await api('/connections', { method: 'POST', body: { userId: other.id } })
      onChange(await api(`/users/${other.id}`))
    } catch (e) {
      toast(errorText(t, e), 'error')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="thread-locked">
      <span>{other.connection === 'PENDING_OUT' ? t('chat.waitingAccept', { name: other.firstName }) : t('chat.connectFirst', { name: other.firstName })}</span>
      {other.connection === 'PENDING_OUT' ? (
        <span className="chip">
          <Clock size={12} />
          {t('people.pending')}
        </span>
      ) : (
        <button type="button" className="btn btn-primary btn-sm" onClick={act} disabled={busy}>
          {busy ? <Spinner /> : other.connection === 'PENDING_IN' ? <Check size={15} /> : <UserPlus size={15} />}
          {other.connection === 'PENDING_IN' ? t('people.accept') : t('people.connect')}
        </button>
      )}
    </div>
  )
}
