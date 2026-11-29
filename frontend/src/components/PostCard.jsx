import { useState } from 'react'
import { Link } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import { Heart, Layers, MessageCircle, Send, Trash2, UserCheck, X } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { api, errorText } from '../lib/api.js'
import { fullName, timeAgo } from '../lib/format.js'
import { ease } from '../lib/hooks.js'
import { useToast } from './Toast.jsx'
import { Avatar, Confirm, UserName } from './ui.jsx'
import { VIS_ICONS, visibilityLabel } from './Composer.jsx'
import { Attachments, Linkify } from './Media.jsx'

export default function PostCard({ post, onChange, onDelete }) {
  const { t, lang } = useI18n()
  const { user } = useAuth()
  const toast = useToast()
  const [open, setOpen] = useState(false)
  const [comments, setComments] = useState(null)
  const [text, setText] = useState('')
  const [sending, setSending] = useState(false)
  const [confirm, setConfirm] = useState(false)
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

  const addComment = async (e) => {
    e.preventDefault()
    if (!text.trim()) return
    setSending(true)
    try {
      const c = await api(`/posts/${post.id}/comments`, { method: 'POST', body: { content: text } })
      setComments((s) => [...(s || []), c])
      setText('')
      onChange({ ...post, comments: post.comments + 1 })
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setSending(false)
    }
  }

  const removeComment = async (id) => {
    try {
      await api(`/posts/${post.id}/comments/${id}`, { method: 'DELETE' })
      setComments((s) => s.filter((c) => c.id !== id))
      onChange({ ...post, comments: Math.max(0, post.comments - 1) })
    } catch (ex) {
      toast(errorText(t, ex), 'error')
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
      className="post glass"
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
              {t(`roles.${post.author.role}`)} · {timeAgo(post.createdAt, lang)}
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
            <button type="button" className="btn btn-ghost btn-icon btn-sm" onClick={() => setConfirm(true)} aria-label={t('common.delete')}>
              <Trash2 size={16} />
            </button>
          )}
        </div>
      </header>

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
            <div className="comments-inner">
              {comments !== null && comments.length === 0 && <p className="muted small">{t('feed.noComments')}</p>}
              {comments?.map((c) => (
                <div key={c.id} className="comment">
                  <Link to={`/app/u/${c.author.id}`}>
                    <Avatar user={c.author} size={28} />
                  </Link>
                  <div className="comment-bubble">
                    <div className="comment-head">
                      <UserName user={c.author} />
                      <span className="meta">{timeAgo(c.createdAt, lang)}</span>
                    </div>
                    <p>{c.content}</p>
                  </div>
                  {(c.author.id === user.id || post.mine) && (
                    <button type="button" className="btn btn-ghost btn-icon btn-xs" onClick={() => removeComment(c.id)} aria-label={t('common.delete')}>
                      <X size={13} />
                    </button>
                  )}
                </div>
              ))}
              <form className="comment-form" onSubmit={addComment}>
                <Avatar user={user} size={28} />
                <input
                  className="input input-sm"
                  value={text}
                  onChange={(e) => setText(e.target.value)}
                  placeholder={t('feed.writeComment')}
                  maxLength={2000}
                />
                <button type="submit" className="btn btn-primary btn-icon btn-sm" disabled={!text.trim() || sending} aria-label={t('common.send')}>
                  <Send size={14} />
                </button>
              </form>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      <Confirm open={confirm} onClose={() => setConfirm(false)} onConfirm={remove} title={t('feed.deleteTitle')} />
    </motion.article>
  )
}
