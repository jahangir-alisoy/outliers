import { Suspense, useCallback, useEffect, useRef, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import { CalendarCheck, ChevronsUpDown, GraduationCap, Home, ListChecks, LogOut, MessagesSquare, Settings, TrendingUp, UserRound, Users } from 'lucide-react'
import { useAuth } from '../auth.jsx'
import { useI18n } from '../i18n.jsx'
import { api } from '../lib/api.js'
import { ease, spring, useInterval } from '../lib/hooks.js'
import { useLiquid } from '../lib/liquid.js'
import { startLive, stopLive, useLive } from '../lib/live.js'
import { fullName } from '../lib/format.js'
import Background from './Background.jsx'
import { Logo } from './Logo.jsx'
import Modal from './Modal.jsx'
import { Avatar, Skeletons, UserName } from './ui.jsx'

export default function AppShell() {
  const { user, logout } = useAuth()
  const { t } = useI18n()
  const location = useLocation()
  const [summary, setSummary] = useState({})
  const [menu, setMenu] = useState(false)

  const loadSummary = useCallback(() => {
    api('/me/summary').then(setSummary).catch(() => {})
  }, [])

  useEffect(() => {
    loadSummary()
    setMenu(false)
    window.scrollTo(0, 0)
  }, [loadSummary, location.pathname])

  useEffect(() => {
    startLive()
    return stopLive
  }, [])

  useLive('message', (m) => {
    if (m?.recipientId === user.id) loadSummary()
  })
  useLive('open', loadSummary)
  useInterval(loadSummary, 60000)

  const mentor = user.role === 'MENTOR'
  const items = [
    { to: '/app', end: true, icon: Home, label: t('nav.feed') },
    { to: '/app/tasks', icon: ListChecks, label: t('nav.tasks'), short: t('nav.tabTasks'), badge: summary.openTasks },
    { to: '/app/events', icon: CalendarCheck, label: t('nav.events') },
    { to: '/app/track', icon: mentor ? GraduationCap : TrendingUp, label: mentor ? t('nav.mentees') : t('nav.track') },
    { to: '/app/chat', icon: MessagesSquare, label: t('nav.chat'), short: t('nav.tabChat'), badge: summary.unreadMessages },
    { to: '/app/people', icon: Users, label: t('nav.people'), badge: summary.pendingRequests },
  ]
  const section = location.pathname.split('/')[2] || 'feed'
  const inThread = /^\/app\/chat\/\d+/.test(location.pathname)

  return (
    <div className={`shell ${inThread ? 'in-thread' : ''}`}>
      <Background />

      <aside className="sidebar glass">
        <Link to="/app" className="side-brand">
          <Logo size={30} />
        </Link>
        <nav className="side-nav">
          {items.map((i) => (
            <SideLink key={i.to} {...i} />
          ))}
        </nav>
        <div className="side-foot">
          <SideLink to="/app/settings" icon={Settings} label={t('nav.settings')} />
          <AccountMenu user={user} onLogout={logout} />
        </div>
      </aside>

      <header className="topbar glass">
        <Link to="/app" className="side-brand">
          <Logo size={28} />
        </Link>
        <button type="button" className="avatar-btn" onClick={() => setMenu(true)} aria-label={t('nav.profile')}>
          <Avatar user={user} size={34} />
        </button>
      </header>

      <main className="main">
        <motion.div
          key={section}
          className={`page page-${section}`}
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.4, ease }}
        >
          <Suspense fallback={<Skeletons n={3} />}>
            <Outlet context={{ summary, reloadSummary: loadSummary }} />
          </Suspense>
        </motion.div>
      </main>

      <TabBar items={items} />

      <Modal open={menu} onClose={() => setMenu(false)} title={fullName(user)} size="sm">
        <div className="menu-list">
          <Link to={`/app/u/${user.id}`} className="menu-item">
            <UserRound size={18} />
            {t('nav.profile')}
          </Link>
          <Link to="/app/settings" className="menu-item">
            <Settings size={18} />
            {t('nav.settings')}
          </Link>
          <button type="button" className="menu-item danger" onClick={logout}>
            <LogOut size={18} />
            {t('nav.logout')}
          </button>
        </div>
      </Modal>
    </div>
  )
}

function AccountMenu({ user, onLogout }) {
  const { t } = useI18n()
  const location = useLocation()
  const [open, setOpen] = useState(false)
  const ref = useRef(null)

  useEffect(() => {
    setOpen(false)
  }, [location.pathname])

  useEffect(() => {
    if (!open) return undefined
    const outside = (e) => {
      if (!ref.current?.contains(e.target)) setOpen(false)
    }
    const key = (e) => e.key === 'Escape' && setOpen(false)
    document.addEventListener('pointerdown', outside)
    document.addEventListener('keydown', key)
    return () => {
      document.removeEventListener('pointerdown', outside)
      document.removeEventListener('keydown', key)
    }
  }, [open])

  return (
    <div className="account" ref={ref}>
      <AnimatePresence>
        {open && (
          <motion.div
            className="account-menu glass"
            role="menu"
            initial={{ opacity: 0, y: 8, scale: 0.97 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 6, scale: 0.98 }}
            transition={{ duration: 0.18, ease }}
          >
            <Link to={`/app/u/${user.id}`} className="menu-item" role="menuitem">
              <UserRound size={17} />
              {t('nav.profile')}
            </Link>
            <Link to="/app/settings" className="menu-item" role="menuitem">
              <Settings size={17} />
              {t('nav.settings')}
            </Link>
            <button type="button" className="menu-item danger" role="menuitem" onClick={onLogout}>
              <LogOut size={17} />
              {t('nav.logout')}
            </button>
          </motion.div>
        )}
      </AnimatePresence>
      <button type="button" className={`side-user ${open ? 'open' : ''}`} onClick={() => setOpen((v) => !v)} aria-haspopup="menu" aria-expanded={open}>
        <Avatar user={user} size={36} />
        <span className="side-user-text">
          <UserName user={user} />
          <span>{t(`roles.${user.role}`)}</span>
        </span>
        <ChevronsUpDown size={16} className="side-user-caret" />
      </button>
    </div>
  )
}

function TabBar({ items }) {
  const location = useLocation()
  const navigate = useNavigate()
  const active = items.findIndex((i) => location.pathname === i.to || (!i.end && location.pathname.startsWith(`${i.to}/`)))
  const { ref, hover, pill, handlers } = useLiquid({ count: items.length, active, onSelect: (index) => navigate(items[index].to) })
  const shown = hover ?? active

  return (
    <nav ref={ref} className="tabbar glass" onContextMenu={(e) => e.preventDefault()} {...handlers}>
      <motion.span className={`tab-pill ${hover !== null ? 'lifted' : ''}`} style={{ ...pill, opacity: shown < 0 ? 0 : 1 }} aria-hidden="true" />
      {items.map((i, index) => (
        <NavLink
          key={i.to}
          to={i.to}
          end={i.end}
          data-liquid
          draggable={false}
          className={() => `tab ${shown === index ? 'active' : ''}`}
          onClick={(e) => {
            if (e.detail > 0) e.preventDefault()
          }}
        >
          <span className="tab-icon">
            <i.icon size={21} strokeWidth={shown === index ? 2.1 : 1.8} />
            {i.badge > 0 && <span className="dot-badge">{i.badge > 9 ? '9+' : i.badge}</span>}
          </span>
          <span className="tab-label">{i.short || i.label}</span>
        </NavLink>
      ))}
    </nav>
  )
}

function SideLink({ to, end, icon: Icon, label, badge }) {
  return (
    <NavLink to={to} end={end} className={({ isActive }) => `side-link ${isActive ? 'active' : ''}`} title={label}>
      {({ isActive }) => (
        <>
          {isActive && <motion.span layoutId="side-pill" className="side-pill" transition={spring} />}
          <Icon size={19} strokeWidth={isActive ? 2.05 : 1.8} />
          <span className="side-label">{label}</span>
          {badge > 0 && <span className="badge">{badge > 99 ? '99+' : badge}</span>}
        </>
      )}
    </NavLink>
  )
}
