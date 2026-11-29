import { useCallback, useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import { motion } from 'framer-motion'
import { GraduationCap, Home, ListChecks, LogOut, MessagesSquare, Settings, TrendingUp, UserRound, Users } from 'lucide-react'
import { useAuth } from '../auth.jsx'
import { useI18n } from '../i18n.jsx'
import { api } from '../lib/api.js'
import { ease, spring, useInterval } from '../lib/hooks.js'
import { fullName } from '../lib/format.js'
import Background from './Background.jsx'
import { Logo } from './Logo.jsx'
import Modal from './Modal.jsx'
import { Avatar, LangSwitch, ThemeToggle, UserName } from './ui.jsx'

/** Glass sidebar on desktop, icon rail on tablets, top bar + floating tab bar on phones. */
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

  useInterval(loadSummary, 20000)

  const mentor = user.role === 'MENTOR'
  const items = [
    { to: '/app', end: true, icon: Home, label: t('nav.feed') },
    { to: '/app/tasks', icon: ListChecks, label: t('nav.tasks'), badge: summary.openTasks },
    { to: '/app/track', icon: mentor ? GraduationCap : TrendingUp, label: mentor ? t('nav.mentees') : t('nav.track') },
    { to: '/app/chat', icon: MessagesSquare, label: t('nav.chat'), badge: summary.unreadMessages },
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
          <div className="side-prefs">
            <LangSwitch id="lang-side" />
            <ThemeToggle />
          </div>
          <Link to={`/app/u/${user.id}`} className="side-user">
            <Avatar user={user} size={36} />
            <span className="side-user-text">
              <UserName user={user} />
              <span>{t(`roles.${user.role}`)}</span>
            </span>
          </Link>
        </div>
      </aside>

      <header className="topbar glass">
        <Link to="/app" className="side-brand">
          <Logo size={28} />
        </Link>
        <div className="row gap-4">
          <ThemeToggle />
          <button type="button" className="avatar-btn" onClick={() => setMenu(true)} aria-label={t('nav.profile')}>
            <Avatar user={user} size={34} />
          </button>
        </div>
      </header>

      <main className="main">
        <motion.div
          key={section}
          className={`page page-${section}`}
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.4, ease }}
        >
          <Outlet context={{ summary, reloadSummary: loadSummary }} />
        </motion.div>
      </main>

      <nav className="tabbar glass">
        {items.map((i) => (
          <NavLink key={i.to} to={i.to} end={i.end} className={({ isActive }) => `tab ${isActive ? 'active' : ''}`}>
            {({ isActive }) => (
              <>
                {isActive && <motion.span layoutId="tab-pill" className="tab-pill" transition={spring} />}
                <span className="tab-icon">
                  <i.icon size={21} strokeWidth={isActive ? 2.1 : 1.8} />
                  {i.badge > 0 && <span className="dot-badge">{i.badge > 9 ? '9+' : i.badge}</span>}
                </span>
                <span className="tab-label">{i.label}</span>
              </>
            )}
          </NavLink>
        ))}
      </nav>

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
          <div className="menu-row">
            <span>{t('nav.language')}</span>
            <LangSwitch id="lang-menu" />
          </div>
          <button type="button" className="menu-item danger" onClick={logout}>
            <LogOut size={18} />
            {t('nav.logout')}
          </button>
        </div>
      </Modal>
    </div>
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
