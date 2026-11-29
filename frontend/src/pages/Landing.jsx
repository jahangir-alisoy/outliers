import { Link } from 'react-router-dom'
import { motion } from 'framer-motion'
import {
  ArrowRight, BellRing, Check, CheckCircle2, Compass, GraduationCap, Hourglass, Languages, ListChecks, LockKeyhole,
  MessagesSquare, TrendingUp,
} from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { ease } from '../lib/hooks.js'
import Background from '../components/Background.jsx'
import { Logo } from '../components/Logo.jsx'
import { LangSwitch, ProgressRing, ThemeToggle } from '../components/ui.jsx'

const FEATURES = [
  { k: 'journal', icon: LockKeyhole },
  { k: 'tasks', icon: ListChecks },
  { k: 'track', icon: TrendingUp },
  { k: 'chat', icon: MessagesSquare },
  { k: 'reminders', icon: BellRing },
  { k: 'languages', icon: Languages },
]

const rise = {
  hidden: { opacity: 0, y: 18 },
  show: { opacity: 1, y: 0, transition: { duration: 0.6, ease } },
}

export default function Landing() {
  const { t } = useI18n()
  const { user } = useAuth()

  return (
    <div className="landing">
      <Background />

      <header className="land-head glass">
        <Link to="/" className="side-brand">
          <Logo size={28} />
        </Link>
        <div className="land-actions">
          <span className="hide-sm">
            <LangSwitch id="lang-land" />
          </span>
          <ThemeToggle />
          {user ? (
            <Link to="/app" className="btn btn-primary btn-sm">
              {t('landing.open')}
            </Link>
          ) : (
            <>
              <Link to="/login" className="btn btn-ghost btn-sm hide-xs">
                {t('auth.login')}
              </Link>
              <Link to="/register" className="btn btn-primary btn-sm">
                {t('landing.start')}
              </Link>
            </>
          )}
        </div>
      </header>

      <section className="hero">
        <motion.div className="hero-copy" initial="hidden" animate="show" transition={{ staggerChildren: 0.08 }}>
          <motion.span variants={rise} className="eyebrow">
            <span className="pulse-dot" />
            {t('landing.eyebrow')}
          </motion.span>
          <motion.h1 variants={rise}>{t('landing.title')}</motion.h1>
          <motion.p variants={rise} className="lead">
            {t('landing.lead')}
          </motion.p>
          <motion.div variants={rise} className="hero-cta">
            <Link to={user ? '/app' : '/register'} className="btn btn-primary btn-lg">
              {user ? t('landing.open') : t('landing.start')}
              <ArrowRight size={18} />
            </Link>
            {!user && (
              <Link to="/login" className="btn btn-glass btn-lg">
                {t('auth.login')}
              </Link>
            )}
          </motion.div>
          <motion.div variants={rise} className="show-sm mt-16">
            <LangSwitch id="lang-land-sm" />
          </motion.div>
        </motion.div>

        <HeroVisual />
      </section>

      <section className="section">
        <div className="section-head">
          <h2>{t('landing.featuresTitle')}</h2>
          <p>{t('landing.featuresLead')}</p>
        </div>
        <div className="features">
          {FEATURES.map((f, i) => (
            <motion.div
              key={f.k}
              className="feature glass"
              initial={{ opacity: 0, y: 18 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true, margin: '-40px' }}
              transition={{ delay: (i % 3) * 0.06, duration: 0.55, ease }}
            >
              <div className="feature-icon">
                <f.icon size={20} strokeWidth={1.8} />
              </div>
              <h3>{t(`landing.f.${f.k}.t`)}</h3>
              <p>{t(`landing.f.${f.k}.d`)}</p>
            </motion.div>
          ))}
        </div>
      </section>

      <section className="section">
        <div className="section-head">
          <h2>{t('landing.rolesTitle')}</h2>
        </div>
        <div className="roles">
          {[
            { k: 'mentee', icon: GraduationCap },
            { k: 'mentor', icon: Compass },
          ].map((r, i) => (
            <motion.div
              key={r.k}
              className="role-card glass"
              initial={{ opacity: 0, y: 18 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true, margin: '-40px' }}
              transition={{ delay: i * 0.08, duration: 0.55, ease }}
            >
              <div className="role-head">
                <span className="feature-icon">
                  <r.icon size={20} strokeWidth={1.8} />
                </span>
                <h3>{t(`landing.${r.k}.t`)}</h3>
              </div>
              <ul>
                {['l1', 'l2', 'l3'].map((l) => (
                  <li key={l}>
                    <Check size={15} strokeWidth={2.4} />
                    {t(`landing.${r.k}.${l}`)}
                  </li>
                ))}
              </ul>
            </motion.div>
          ))}
        </div>
      </section>

      <section className="section">
        <div className="section-head">
          <h2>{t('landing.stepsTitle')}</h2>
        </div>
        <div className="steps">
          {['s1', 's2', 's3'].map((s, i) => (
            <motion.div
              key={s}
              className="step"
              initial={{ opacity: 0, y: 14 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true, margin: '-40px' }}
              transition={{ delay: i * 0.08, duration: 0.5, ease }}
            >
              <span className="step-n">0{i + 1}</span>
              <h3>{t(`landing.${s}.t`)}</h3>
              <p>{t(`landing.${s}.d`)}</p>
            </motion.div>
          ))}
        </div>
      </section>

      <section className="section">
        <motion.div
          className="cta glass"
          initial={{ opacity: 0, y: 18 }}
          whileInView={{ opacity: 1, y: 0 }}
          viewport={{ once: true, margin: '-40px' }}
          transition={{ duration: 0.6, ease }}
        >
          <h2>{t('landing.ctaTitle')}</h2>
          <p>{t('landing.ctaLead')}</p>
          <Link to={user ? '/app' : '/register'} className="btn btn-primary btn-lg">
            {user ? t('landing.open') : t('landing.start')}
            <ArrowRight size={18} />
          </Link>
        </motion.div>
      </section>

      <footer className="land-foot">
        <Logo size={22} />
        <span>
          © {new Date().getFullYear()} Outliers · {t('landing.footer')}
        </span>
      </footer>
    </div>
  )
}

/** A composed preview built from the app's own components. */
function HeroVisual() {
  const { t } = useI18n()
  const weeks = [2, 3, 1, 4, 3, 5, 4, 6]
  const max = Math.max(...weeks)
  return (
    <motion.div className="hero-visual" initial={{ opacity: 0, scale: 0.96 }} animate={{ opacity: 1, scale: 1 }} transition={{ duration: 0.9, ease, delay: 0.15 }}>
      <div className="hv hv-1 glass">
        <div className="row gap-14">
          <ProgressRing value={72} size={86} stroke={8} />
          <div className="hv-col">
            <span className="hv-label">{t('landing.demo.progress')}</span>
            <span className="hv-sub">{t('landing.demo.week')}</span>
            <div className="hv-bars">
              {weeks.map((w, i) => (
                <motion.span
                  key={i}
                  initial={{ height: 0 }}
                  animate={{ height: `${(w / max) * 100}%` }}
                  transition={{ delay: 0.5 + i * 0.06, duration: 0.6, ease }}
                  className={i === weeks.length - 1 ? 'current' : ''}
                />
              ))}
            </div>
          </div>
        </div>
      </div>

      <div className="hv hv-2 glass">
        <span className="task-status s-SUBMITTED">
          <Hourglass size={18} />
        </span>
        <div className="hv-col">
          <strong>{t('landing.demo.task')}</strong>
          <div className="row gap-6 wrap">
            <span className="chip">{t('landing.demo.due')}</span>
            <span className="chip">{t('landing.demo.review')}</span>
          </div>
        </div>
        <motion.span
          className="hv-check"
          initial={{ scale: 0, rotate: -30 }}
          animate={{ scale: 1, rotate: 0 }}
          transition={{ delay: 1.1, type: 'spring', stiffness: 500, damping: 18 }}
        >
          <CheckCircle2 size={22} />
        </motion.span>
      </div>

      <div className="hv hv-3 glass">
        <span className="hv-from">
          <Compass size={13} />
          {t('landing.demo.from')}
        </span>
        <p className="hv-msg">{t('landing.demo.msg')}</p>
      </div>
    </motion.div>
  )
}
