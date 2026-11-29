import { useCallback, useEffect, useState } from 'react'
import { Link, useOutletContext } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import { Check, Clock, Inbox, MapPin, MessageCircle, Search, UserMinus, UserPlus, Users, X } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { api, errorText } from '../lib/api.js'
import { fullName } from '../lib/format.js'
import { ease } from '../lib/hooks.js'
import { useToast } from '../components/Toast.jsx'
import { Avatar, Confirm, Empty, PageHead, Segmented, Skeletons } from '../components/ui.jsx'

export default function People() {
  const { t } = useI18n()
  const { user } = useAuth()
  const toast = useToast()
  const { reloadSummary } = useOutletContext()
  const [tab, setTab] = useState('connections')
  const [conns, setConns] = useState(null)
  const [found, setFound] = useState(null)
  const [q, setQ] = useState('')
  const [removing, setRemoving] = useState(null)

  const loadConns = useCallback(
    () =>
      api('/connections')
        .then(setConns)
        .catch(() => setConns({ active: [], incoming: [], outgoing: [] })),
    [],
  )
  const search = useCallback(
    (query) =>
      api(`/users?q=${encodeURIComponent(query)}`)
        .then(setFound)
        .catch(() => setFound([])),
    [],
  )

  useEffect(() => {
    loadConns()
  }, [loadConns])

  useEffect(() => {
    if (tab !== 'discover') return
    const id = setTimeout(() => search(q), q ? 250 : 0)
    return () => clearTimeout(id)
  }, [tab, q, search])

  const act = async (fn, msg) => {
    try {
      await fn()
      await loadConns()
      if (tab === 'discover') await search(q)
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
            { value: 'connections', label: t('people.connections'), count: conns?.active.length },
            { value: 'requests', label: t('people.requests'), count: requestCount },
            { value: 'discover', label: t('people.discover') },
          ]}
        />
      </div>

      {tab === 'connections' &&
        (conns === null ? (
          <Skeletons n={3} height={76} />
        ) : conns.active.length === 0 ? (
          <Empty
            icon={Users}
            title={t('people.noConnections')}
            hint={t('people.noConnectionsHint')}
            action={
              <button type="button" className="btn btn-primary btn-sm" onClick={() => setTab('discover')}>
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

      {tab === 'discover' && (
        <>
          <div className="search glass">
            <Search size={17} />
            <input
              value={q}
              onChange={(e) => setQ(e.target.value)}
              placeholder={user.role === 'MENTEE' ? t('people.searchMentors') : t('people.searchMentees')}
              aria-label={t('people.discover')}
            />
            {q && (
              <button type="button" className="btn btn-ghost btn-icon btn-xs" onClick={() => setQ('')} aria-label={t('common.close')}>
                <X size={14} />
              </button>
            )}
          </div>
          {found === null ? (
            <Skeletons n={3} height={76} />
          ) : found.length === 0 ? (
            <Empty icon={Search} title={t('people.noResults')} />
          ) : (
            <List>
              {found.map((p, i) => (
                <PersonRow key={p.id} person={p} index={i}>
                  {p.connection === 'NONE' && (
                    <button type="button" className="btn btn-primary btn-sm" onClick={() => connect(p.id)}>
                      <UserPlus size={15} />
                      {t('people.connect')}
                    </button>
                  )}
                  {p.connection === 'PENDING_OUT' && (
                    <span className="chip">
                      <Clock size={12} />
                      {t('people.pending')}
                    </span>
                  )}
                  {p.connection === 'PENDING_IN' && (
                    <button type="button" className="btn btn-primary btn-sm" onClick={() => accept(p.connectionId)}>
                      <Check size={15} />
                      {t('people.accept')}
                    </button>
                  )}
                  {p.connection === 'ACTIVE' && (
                    <Link to={`/app/chat/${p.id}`} className="btn btn-glass btn-sm">
                      <MessageCircle size={15} />
                      <span className="hide-xs">{t('people.message')}</span>
                    </Link>
                  )}
                </PersonRow>
              ))}
            </List>
          )}
        </>
      )}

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
          <strong>{fullName(person)}</strong>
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
