import { useCallback, useEffect, useState } from 'react'
import { Link, useOutletContext } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import { Check, Clock, Inbox, MapPin, MessageCircle, Search, UserMinus, UserPlus, Users, X } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { api, errorText } from '../lib/api.js'
import { fullName } from '../lib/format.js'
import { ease } from '../lib/hooks.js'
import { useToast } from '../components/Toast.jsx'
import { Avatar, Confirm, Empty, PageHead, Segmented, Skeletons, UserName } from '../components/ui.jsx'

export default function People() {
  const { t } = useI18n()
  const toast = useToast()
  const { reloadSummary } = useOutletContext()
  const [tab, setTab] = useState('all')
  const [role, setRole] = useState('')
  const [q, setQ] = useState('')
  const [people, setPeople] = useState(null)
  const [conns, setConns] = useState(null)
  const [removing, setRemoving] = useState(null)

  const loadConns = useCallback(
    () =>
      api('/connections')
        .then(setConns)
        .catch(() => setConns({ active: [], incoming: [], outgoing: [] })),
    [],
  )
  const search = useCallback(
    (query, r) =>
      api(`/users?q=${encodeURIComponent(query)}${r ? `&role=${r}` : ''}`)
        .then(setPeople)
        .catch(() => setPeople([])),
    [],
  )

  useEffect(() => {
    loadConns()
  }, [loadConns])

  useEffect(() => {
    if (tab !== 'all') return
    const id = setTimeout(() => search(q, role), q ? 250 : 0)
    return () => clearTimeout(id)
  }, [tab, q, role, search])

  const act = async (fn, msg) => {
    try {
      await fn()
      await loadConns()
      if (tab === 'all') await search(q, role)
      if (msg) toast(msg)
      reloadSummary()
    } catch (e) {
      toast(errorText(t, e), 'error')
      throw e
    }
  }

  const connect = (id) => act(() => api('/connections', { method: 'POST', body: { userId: id } }), t('people.requestSent')).catch(() => {})
  const accept = (id) => act(() => api(`/connections/${id}/accept`, { method: 'POST' }), t('people.accepted')).catch(() => {})
  const drop = (id) => act(() => api(`/connections/${id}`, { method: 'DELETE' })).catch(() => {})

  const requestCount = (conns?.incoming.length || 0) + (conns?.outgoing.length || 0)

  return (
    <>
      <PageHead title={t('people.title')} subtitle={t('people.subtitle')} />
      <div className="toolbar">
        <Segmented
          id="people-tabs"
          value={tab}
          onChange={setTab}
          options={[
            { value: 'all', label: t('people.all') },
            { value: 'connections', label: t('people.connections'), count: conns?.active.length },
            { value: 'requests', label: t('people.requests'), count: requestCount },
          ]}
        />
      </div>

      {tab === 'all' && (
        <>
          <div className="people-filters">
            <div className="search glass">
              <Search size={17} />
              <input value={q} onChange={(e) => setQ(e.target.value)} placeholder={t('people.search')} aria-label={t('people.search')} />
              {q && (
                <button type="button" className="btn btn-ghost btn-icon btn-xs" onClick={() => setQ('')} aria-label={t('common.close')}>
                  <X size={14} />
                </button>
              )}
            </div>
            <Segmented
              id="people-role"
              size="sm"
              value={role}
              onChange={setRole}
              options={[
                { value: '', label: t('people.everyone') },
                { value: 'MENTOR', label: t('people.mentors') },
                { value: 'MENTEE', label: t('people.mentees') },
              ]}
            />
          </div>
          {people === null ? (
            <Skeletons n={4} height={76} />
          ) : people.length === 0 ? (
            <Empty icon={Search} title={t('people.noResults')} />
          ) : (
            <List>
              {people.map((p, i) => (
                <PersonRow key={p.id} person={p} index={i}>
                  <DirectoryActions person={p} onConnect={connect} onAccept={accept} />
                </PersonRow>
              ))}
            </List>
          )}
        </>
      )}

      {tab === 'connections' &&
        (conns === null ? (
          <Skeletons n={3} height={76} />
        ) : conns.active.length === 0 ? (
          <Empty
            icon={Users}
            title={t('people.noConnections')}
            hint={t('people.noConnectionsHint')}
            action={
              <button type="button" className="btn btn-primary btn-sm" onClick={() => setTab('all')}>
                <Search size={15} />
                {t('people.discover')}
              </button>
            }
          />
        ) : (
          <List>
            {conns.active.map((c, i) => (
              <PersonRow key={c.id} person={c.user} index={i}>
                <Link to={`/app/chat/${c.user.id}`} className="btn btn-glass btn-sm">
                  <MessageCircle size={15} />
                  <span className="hide-xs">{t('people.message')}</span>
                </Link>
                <button type="button" className="btn btn-ghost btn-icon btn-sm" onClick={() => setRemoving(c)} aria-label={t('people.remove')} title={t('people.remove')}>
                  <UserMinus size={16} />
                </button>
              </PersonRow>
            ))}
          </List>
        ))}

      {tab === 'requests' &&
        (conns === null ? (
          <Skeletons n={2} height={76} />
        ) : requestCount === 0 ? (
          <Empty icon={Inbox} title={t('people.noRequests')} />
        ) : (
          <>
            {conns.incoming.length > 0 && <h3 className="section-label">{t('people.incoming')}</h3>}
            <List>
              {conns.incoming.map((c, i) => (
                <PersonRow key={c.id} person={c.user} index={i}>
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => drop(c.id)}>
                    <X size={15} />
                    <span className="hide-xs">{t('people.decline')}</span>
                  </button>
                  <button type="button" className="btn btn-primary btn-sm" onClick={() => accept(c.id)}>
                    <Check size={15} />
                    {t('people.accept')}
                  </button>
                </PersonRow>
              ))}
            </List>
            {conns.outgoing.length > 0 && <h3 className="section-label">{t('people.outgoing')}</h3>}
            <List>
              {conns.outgoing.map((c, i) => (
                <PersonRow key={c.id} person={c.user} index={i}>
                  <span className="chip">
                    <Clock size={12} />
                    {t('people.pending')}
                  </span>
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => drop(c.id)}>
                    {t('people.cancel')}
                  </button>
                </PersonRow>
              ))}
            </List>
          </>
        ))}

      <Confirm
        open={!!removing}
        onClose={() => setRemoving(null)}
        title={t('people.removeTitle')}
        text={removing ? fullName(removing.user) : ''}
        confirmLabel={t('people.remove')}
        onConfirm={() => act(() => api(`/connections/${removing.id}`, { method: 'DELETE' }))}
      />
    </>
  )
}

/** Connect / pending / accept for the other role; message for connections and people with the same role. */
function DirectoryActions({ person, onConnect, onAccept }) {
  const { t } = useI18n()
  switch (person.connection) {
    case 'NONE':
      return (
        <button type="button" className="btn btn-primary btn-sm" onClick={() => onConnect(person.id)}>
          <UserPlus size={15} />
          {t('people.connect')}
        </button>
      )
    case 'PENDING_OUT':
      return (
        <span className="chip">
          <Clock size={12} />
          {t('people.pending')}
        </span>
      )
    case 'PENDING_IN':
      return (
        <button type="button" className="btn btn-primary btn-sm" onClick={() => onAccept(person.connectionId)}>
          <Check size={15} />
          {t('people.accept')}
        </button>
      )
    default:
      return (
        <Link to={`/app/chat/${person.id}`} className="btn btn-glass btn-sm">
          <MessageCircle size={15} />
          <span className="hide-xs">{t('people.message')}</span>
        </Link>
      )
  }
}

function List({ children }) {
  return (
    <div className="people-list">
      <AnimatePresence initial={false}>{children}</AnimatePresence>
    </div>
  )
}

function PersonRow({ person, index = 0, children }) {
  const { t } = useI18n()
  return (
    <motion.div
      layout
      className="person glass"
      initial={{ opacity: 0, y: 10 }}
      animate={{ opacity: 1, y: 0 }}
      exit={{ opacity: 0, scale: 0.97, transition: { duration: 0.15 } }}
      transition={{ delay: Math.min(index, 8) * 0.03, duration: 0.35, ease }}
    >
      <Link to={`/app/u/${person.id}`} className="person-id">
        <Avatar user={person} size={46} />
        <span className="person-text">
          <UserName user={person} />
          <span className="person-sub">
            <span className="role-chip">{t(`roles.${person.role}`)}</span>
            {person.headline && <span className="truncate">{person.headline}</span>}
          </span>
          {person.location && (
            <span className="person-loc">
              <MapPin size={12} />
              {person.location}
            </span>
          )}
        </span>
      </Link>
      <div className="person-actions">{children}</div>
    </motion.div>
  )
}
