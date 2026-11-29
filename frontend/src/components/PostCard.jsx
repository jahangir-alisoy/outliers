import { useState } from 'react'
import { Link } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import { Crown, Heart, Layers, MessageCircle, Pencil, Sparkles, Target, Trash2, Trophy, UserCheck } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { api, errorText } from '../lib/api.js'
import { fullName, timeAgo } from '../lib/format.js'
import { ease } from '../lib/hooks.js'
import { ACHIEVEMENT_ICONS } from '../lib/icons.js'
import { useToast } from './Toast.jsx'
import { Avatar, Confirm, MoreMenu, Spinner, UserName } from './ui.jsx'
import Composer, { VIS_ICONS, visibilityLabel } from './Composer.jsx'
import Comments from './Comments.jsx'
import Modal from './Modal.jsx'
import { Attachments, Linkify } from './Media.jsx'

export default function PostCard({ post, onChange, onDelete }) {
  const { t, lang } = useI18n()
  const toast = useToast()
  const [open, setOpen] = useState(false)
  const [comments, setComments] = useState(null)
  const [confirm, setConfirm] = useState(false)
  const [editing, setEditing] = useState(false)
  const [menuOpen, setMenuOpen] = useState(false)
  const VisIcon = VIS_ICONS[post.visibility]

  const like = async () => {
    const before = post
    onChange({ ...post, liked: !post.liked, likes: post.likes + (post.liked ? -1 : 1) })
    try {
      onChange(await api(`/posts/${post.id}/like`, { method: 'POST' }))
    } catch {
      onChange(before)
    }
  }

  const toggleComments = () => {
    setOpen((o) => !o)
    if (comments === null) {
      api(`/posts/${post.id}/comments`)
        .then(setComments)
        .catch(() => setComments([]))
    }
  }

  const remove = async () => {
    try {
      await api(`/posts/${post.id}`, { method: 'DELETE' })
      onDelete()
      toast(t('feed.deleted'))
    } catch (ex) {
      toast(errorText(t, ex), 'error')
      throw ex
    }
  }

  return (
    <motion.article
      layout="position"
      className={`post glass ${post.author.role === 'MENTOR' ? 'post-mentor' : ''} ${menuOpen ? 'menu-open' : ''}`}
      initial={{ opacity: 0, y: 14 }}
      animate={{ opacity: 1, y: 0 }}
      exit={{ opacity: 0, scale: 0.98, transition: { duration: 0.18 } }}
      transition={{ duration: 0.4, ease }}
    >
      <header className="post-head">
        <Link to={`/app/u/${post.author.id}`} className="post-author">
          <Avatar user={post.author} size={42} />
          <span className="post-author-text">
            <UserName user={post.author} />
            <span className="meta">
              {post.author.role === 'MENTOR' ? (
                <span className="mentor-pill">
                  <Crown size={11} />
                  {t('roles.MENTOR')}
                </span>
              ) : (
                t(`roles.${post.author.role}`)
              )}{' '}
              · {timeAgo(post.createdAt, lang)}
              {post.editedAt && ` · ${t('feed.edited')}`}
            </span>
          </span>
        </Link>
        <div className="row gap-4">
          {post.group ? (
            <span className="vis-tag labelled" title={visibilityLabel(t, 'GROUP')}>
              <Layers size={13} />
              <span>{post.group.name}</span>
            </span>
          ) : (
            <span
              className={`vis-tag ${post.mine ? 'labelled' : ''}`}
              title={post.mine ? visibilityLabel(t, post.visibility) : undefined}
            >
              <VisIcon size={13} />
              {post.mine && <span>{visibilityLabel(t, post.visibility)}</span>}
            </span>
          )}
          {post.mine && (
            <MoreMenu
              label={t('common.more')}
              onOpenChange={setMenuOpen}
              items={[
                { icon: Pencil, label: t('common.edit'), onClick: () => setEditing(true) },
                { icon: Trash2, label: t('common.delete'), danger: true, onClick: () => setConfirm(true) },
              ]}
            />
          )}
        </div>
      </header>

      {post.kind !== 'POST' && post.highlight && <Milestone post={post} />}
      {post.content && (
        <p className="post-body">
          <Linkify text={post.content} />
        </p>
      )}
      <Attachments files={post.files} links={post.links} />
      {post.mine && post.visibility === 'CUSTOM' && post.viewers?.length > 0 && (
        <div className="post-viewers">
          <UserCheck size={13} />
          <span>
            {t('feed.visibleTo')}: {post.viewers.map(fullName).join(', ')}
          </span>
        </div>
      )}

      <footer className="post-actions">
        <button type="button" className={`act ${post.liked ? 'liked' : ''}`} onClick={like} aria-pressed={post.liked}>
          <motion.span
            key={String(post.liked)}
            className="act-icon"
            initial={post.liked ? { scale: 0.4 } : false}
            animate={{ scale: 1 }}
            transition={{ type: 'spring', stiffness: 700, damping: 14 }}
          >
            <Heart size={17} fill={post.liked ? 'currentColor' : 'none'} />
          </motion.span>
          {post.likes > 0 && <span>{post.likes}</span>}
        </button>
        <button type="button" className={`act ${open ? 'on' : ''}`} onClick={toggleComments} aria-expanded={open}>
          <MessageCircle size={17} />
          {post.comments > 0 && <span>{post.comments}</span>}
        </button>
      </footer>

      <AnimatePresence initial={false}>
        {open && (
          <motion.div
            className="comments"
            initial={{ height: 0, opacity: 0 }}
            animate={{ height: 'auto', opacity: 1 }}
            exit={{ height: 0, opacity: 0 }}
            transition={{ duration: 0.28, ease }}
          >
            {comments === null ? (
              <div className="comments-inner comments-loading">
                <Spinner />
              </div>
            ) : (
              <Comments
                post={post}
                comments={comments}
                setComments={setComments}
                onCount={(d) => onChange({ ...post, comments: Math.max(0, post.comments + d) })}
              />
            )}
          </motion.div>
        )}
      </AnimatePresence>

      <Confirm open={confirm} onClose={() => setConfirm(false)} onConfirm={remove} title={t('feed.deleteTitle')} />
      <Modal open={editing} onClose={() => setEditing(false)} title={t('feed.editPost')}>
        {editing && (
          <Composer
            post={post}
            onSaved={(p) => {
              onChange(p)
              setEditing(false)
            }}
          />
        )}
      </Modal>
    </motion.article>
  )
}

function Milestone({ post }) {
  const { t } = useI18n()
  const goal = post.kind === 'GOAL'
  const Icon = goal ? Target : ACHIEVEMENT_ICONS[post.highlight.icon] || Trophy
  return (
    <div className={`milestone ${goal ? 'milestone-goal' : 'milestone-award'}`}>
      <motion.span
        className="milestone-icon"
        initial={{ scale: 0.6, rotate: -14, opacity: 0 }}
        whileInView={{ scale: 1, rotate: 0, opacity: 1 }}
        viewport={{ once: true }}
        transition={{ type: 'spring', stiffness: 320, damping: 15 }}
      >
        <Icon size={26} />
      </motion.span>
      <span className="milestone-text">
        <span className="milestone-label">
          <Sparkles size={13} />
          {t(`feed.milestone.${post.kind}`)}
        </span>
        <strong>{post.highlight.title}</strong>
        {post.highlight.by && <span className="milestone-by">{t('feed.awardedBy', { name: fullName(post.highlight.by) })}</span>}
      </span>
    </div>
  )
}
