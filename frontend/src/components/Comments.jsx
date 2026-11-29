import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Check, Send, X } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { api, errorText } from '../lib/api.js'
import { timeAgo } from '../lib/format.js'
import { useToast } from './Toast.jsx'
import { Linkify } from './Media.jsx'
import { Avatar, Confirm, Spinner, UserName } from './ui.jsx'

export default function Comments({ post, comments, setComments, onCount }) {
  const { t, lang } = useI18n()
  const { user } = useAuth()
  const toast = useToast()
  const [replyTo, setReplyTo] = useState(null)
  const [editing, setEditing] = useState(null)
  const [removing, setRemoving] = useState(null)

  const top = comments.filter((c) => !c.parentId)
  const repliesOf = (id) => comments.filter((c) => c.parentId === id)

  const add = async (content, parentId) => {
    const c = await api(`/posts/${post.id}/comments`, { method: 'POST', body: { content, parentId } })
    setComments((s) => [...s, c])
    onCount(1)
  }

  const save = async (c, content) => {
    const updated = await api(`/posts/${post.id}/comments/${c.id}`, { method: 'PUT', body: { content } })
    setComments((s) => s.map((x) => (x.id === c.id ? updated : x)))
    setEditing(null)
  }

  const remove = async () => {
    const c = removing
    try {
      await api(`/posts/${post.id}/comments/${c.id}`, { method: 'DELETE' })
    } catch (ex) {
      toast(errorText(t, ex), 'error')
      throw ex
    }
    onCount(-comments.filter((x) => x.id === c.id || x.parentId === c.id).length)
    setComments((s) => s.filter((x) => x.id !== c.id && x.parentId !== c.id))
  }

  const item = (c, reply) => (
    <div key={c.id} className={`comment ${reply ? 'reply' : ''}`}>
      <Link to={`/app/u/${c.author.id}`}>
        <Avatar user={c.author} size={reply ? 24 : 28} />
      </Link>
      <div className="comment-main">
        {editing === c.id ? (
          <CommentForm initial={c.content} autoFocus edit onSubmit={(v) => save(c, v)} onCancel={() => setEditing(null)} />
        ) : (
          <>
            <div className="comment-bubble">
              <div className="comment-head">
                <UserName user={c.author} />
                <span className="meta">
                  {timeAgo(c.createdAt, lang)}
                  {c.editedAt && ` · ${t('feed.edited')}`}
                </span>
              </div>
              <p>
                <Linkify text={c.content} />
              </p>
            </div>
            <div className="comment-actions">
              <button type="button" onClick={() => setReplyTo(c.parentId || c.id)}>
                {t('feed.reply')}
              </button>
              {c.author.id === user.id && (
                <button type="button" onClick={() => setEditing(c.id)}>
                  {t('common.edit')}
                </button>
              )}
              {(c.author.id === user.id || post.mine) && (
                <button type="button" onClick={() => setRemoving(c)}>
                  {t('common.delete')}
                </button>
              )}
            </div>
          </>
        )}
      </div>
    </div>
  )

  return (
    <div className="comments-inner">
      {comments.length === 0 && <p className="muted small">{t('feed.noComments')}</p>}
      {top.map((c) => (
        <div key={c.id} className="thread">
          {item(c, false)}
          {(repliesOf(c.id).length > 0 || replyTo === c.id) && (
            <div className="replies">
              {repliesOf(c.id).map((r) => item(r, true))}
              {replyTo === c.id && (
                <div className="comment reply">
                  <Avatar user={user} size={24} />
                  <CommentForm
                    autoFocus
                    placeholder={t('feed.replyTo', { name: c.author.firstName })}
                    onSubmit={async (v) => {
                      await add(v, c.id)
                      setReplyTo(null)
                    }}
                    onCancel={() => setReplyTo(null)}
                  />
                </div>
              )}
            </div>
          )}
        </div>
      ))}
      <div className="comment">
        <Avatar user={user} size={28} />
        <CommentForm placeholder={t('feed.writeComment')} onSubmit={(v) => add(v, null)} />
      </div>
      <Confirm open={!!removing} onClose={() => setRemoving(null)} onConfirm={remove} title={t('feed.deleteComment')} />
    </div>
  )
}

function CommentForm({ initial = '', placeholder, autoFocus, edit, onSubmit, onCancel }) {
  const { t } = useI18n()
  const toast = useToast()
  const [text, setText] = useState(initial)
  const [busy, setBusy] = useState(false)

  const submit = async (e) => {
    e.preventDefault()
    if (!text.trim() || busy) return
    setBusy(true)
    try {
      await onSubmit(text)
      setText('')
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setBusy(false)
    }
  }

  return (
    <form className="comment-form" onSubmit={submit}>
      <input
        className="input input-sm"
        value={text}
        onChange={(e) => setText(e.target.value)}
        onKeyDown={(e) => e.key === 'Escape' && onCancel?.()}
        placeholder={placeholder}
        maxLength={2000}
        autoFocus={autoFocus}
      />
      {onCancel && (
        <button type="button" className="btn btn-ghost btn-icon btn-sm" onClick={onCancel} aria-label={t('common.cancel')}>
          <X size={15} />
        </button>
      )}
      <button type="submit" className="btn btn-primary btn-icon btn-sm" disabled={!text.trim() || busy} aria-label={edit ? t('common.save') : t('common.send')}>
        {busy ? <Spinner /> : edit ? <Check size={14} /> : <Send size={14} />}
      </button>
    </form>
  )
}
