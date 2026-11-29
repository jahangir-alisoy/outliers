import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { AnimatePresence } from 'framer-motion'
import {
  Check, Clock, Compass, Github, Globe, GraduationCap, Instagram, Linkedin, MapPin, MessageCircle, Newspaper,
  Pencil, Send, TrendingUp, Twitter, UserPlus,
} from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { api, errorText } from '../lib/api.js'
import { fmtDate, fullName, socialHref } from '../lib/format.js'
import PostCard from '../components/PostCard.jsx'
import { useToast } from '../components/Toast.jsx'
import { Avatar, Empty, Skeletons, VerifiedBadge } from '../components/ui.jsx'

export const SOCIALS = [
  { key: 'linkedin', icon: Linkedin, label: 'LinkedIn' },
  { key: 'github', icon: Github, label: 'GitHub' },
  { key: 'instagram', icon: Instagram, label: 'Instagram' },
  { key: 'telegram', icon: Send, label: 'Telegram' },
  { key: 'twitter', icon: Twitter, label: 'X' },
  { key: 'website', icon: Globe, label: 'Website' },
]

export default function Profile() {
  const { id } = useParams()
  const pid = Number(id)
  const { t, lang } = useI18n()
  const { user } = useAuth()
  const toast = useToast()
  const [p, setP] = useState(null)
  const [posts, setPosts] = useState(null)
  const [missing, setMissing] = useState(false)

  useEffect(() => {
    setP(null)
    setPosts(null)
    setMissing(false)
    api(`/users/${pid}`)
      .then(setP)
      .catch(() => setMissing(true))
    api(`/posts?authorId=${pid}`)
      .then(setPosts)
      .catch(() => setPosts([]))
  }, [pid])

  const connect = async () => {
    try {
      if (p.connection === 'PENDING_IN') await api(`/connections/${p.connectionId}/accept`, { method: 'POST' })
      else await api('/connections', { method: 'POST', body: { userId: p.id } })
      setP(await api(`/users/${pid}`))
    } catch (e) {
      toast(errorText(t, e), 'error')
    }
  }

  if (missing) return <Empty icon={Compass} title={t('errors.not_found')} />
  if (!p) return <Skeletons n={2} height={220} />

  const self = p.connection === 'SELF'
  const links = SOCIALS.filter((s) => p.socials?.[s.key])
  const RoleIcon = p.role === 'MENTOR' ? Compass : GraduationCap

  return (
    <>
      <section className="profile glass">
        <div className={`cover ${p.coverUrl ? 'has-image' : ''}`} style={p.coverUrl ? { backgroundImage: `url(${p.coverUrl})` } : undefined} />
        <div className="profile-main">
          <Avatar user={p} size={104} className="avatar-xl" />
          <div className="profile-row">
            <div className="profile-id">
              <h1 className="profile-name">
                <span>{fullName(p)}</span>
                {p.verified && <VerifiedBadge />}
              </h1>
              <div className="row gap-8 wrap">
                <span className="chip">
                  <RoleIcon size={13} />
                  {t(`roles.${p.role}`)}
                </span>
                {p.location && (
                  <span className="meta row gap-4">
                    <MapPin size={13} />
                    {p.location}
                  </span>
                )}
                <span className="meta">{t('profile.memberSince', { date: fmtDate(p.createdAt, lang, { month: 'long', year: 'numeric' }) })}</span>
              </div>
            </div>
            <div className="profile-actions">
              {self ? (
                <Link to="/app/settings" className="btn btn-glass">
                  <Pencil size={16} />
                  {t('profile.edit')}
                </Link>
              ) : (
                <>
                  {p.connection === 'ACTIVE' && user.role === 'MENTOR' && p.role === 'MENTEE' && (
                    <Link to={`/app/track/${p.id}`} className="btn btn-glass">
                      <TrendingUp size={16} />
                      {t('profile.viewTrack')}
                    </Link>
                  )}
                  {p.connection === 'NONE' && (
                    <button type="button" className="btn btn-glass" onClick={connect}>
                      <UserPlus size={16} />
                      {t('people.connect')}
                    </button>
                  )}
                  {p.connection === 'PENDING_IN' && (
                    <button type="button" className="btn btn-glass" onClick={connect}>
                      <Check size={16} />
                      {t('people.accept')}
                    </button>
                  )}
                  {p.connection === 'PENDING_OUT' && (
                    <span className="chip chip-lg">
                      <Clock size={14} />
                      {t('people.pending')}
                    </span>
                  )}
                  <Link to={`/app/chat/${p.id}`} className="btn btn-primary">
                    <MessageCircle size={16} />
                    {t('profile.message')}
                  </Link>
                </>
              )}
            </div>
          </div>
          {p.headline && <p className="headline">{p.headline}</p>}
          {p.bio && <p className="bio">{p.bio}</p>}
          {links.length > 0 && (
            <div className="socials">
              {links.map((s) => (
                <a key={s.key} href={socialHref(s.key, p.socials[s.key])} target="_blank" rel="noopener noreferrer" className="social" title={s.label}>
                  <s.icon size={16} />
                  <span>{s.label}</span>
                </a>
              ))}
            </div>
          )}
        </div>
      </section>

      <h3 className="section-label">{t('profile.posts')}</h3>
      {posts === null ? (
        <Skeletons n={2} height={140} />
      ) : posts.length === 0 ? (
        <Empty compact icon={Newspaper} title={t('profile.noPosts')} />
      ) : (
        <div className="stack">
          <AnimatePresence initial={false}>
            {posts.map((post) => (
              <PostCard
                key={post.id}
                post={post}
                onChange={(np) => setPosts((s) => s.map((x) => (x.id === np.id ? np : x)))}
                onDelete={() => setPosts((s) => s.filter((x) => x.id !== post.id))}
              />
            ))}
          </AnimatePresence>
        </div>
      )}
    </>
  )
}
