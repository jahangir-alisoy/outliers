import { useRef, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { Check, ChevronDown, Globe, ImagePlus, Layers, Link2, Lock, Paperclip, Play, Plus, Send, UserCheck, Users, X } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { api, errorText, fileUrl, upload } from '../lib/api.js'
import { fmtSize, fullName, linkLabel } from '../lib/format.js'
import { useToast } from './Toast.jsx'
import Modal from './Modal.jsx'
import { isImage, isVideo } from './Media.jsx'
import { AutoTextarea, Avatar, Empty, FileIcon, Skeletons, Spinner } from './ui.jsx'

export const VIS_ICONS = { PUBLIC: Globe, CONNECTIONS: Users, GROUP: Layers, CUSTOM: UserCheck, PRIVATE: Lock }

export function visibilityLabel(t, value) {
  return t(`feed.vis.${value}`)
}

const MEDIA_ACCEPT = 'image/png,image/jpeg,image/webp,image/gif,video/mp4,video/webm,video/quicktime,.m4v'
const FILE_ACCEPT = '.pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.odt,.ods,.odp,.rtf,.txt,.md,.csv,.zip'
const MAX_FILES = 10
const MAX_LINKS = 5
const MB = 1024 * 1024
const normalize = (v) => (/^https?:\/\//i.test(v) ? v : `https://${v}`)

export default function Composer({ onPosted, post, onSaved }) {
  const { t } = useI18n()
  const { user } = useAuth()
  const toast = useToast()
  const editing = !!post
  const [text, setText] = useState(post?.content || '')
  const [vis, setVis] = useState(post?.visibility || 'PUBLIC')
  const [viewers, setViewers] = useState(post?.viewers?.map((v) => v.id) || [])
  const [group, setGroup] = useState(post?.group || null)
  const [files, setFiles] = useState(post?.files || [])
  const [links, setLinks] = useState(post?.links || [])
  const [linkDraft, setLinkDraft] = useState(null)
  const [uploading, setUploading] = useState(0)
  const [busy, setBusy] = useState(false)
  const [picker, setPicker] = useState(false)
  const [people, setPeople] = useState(null)
  const [groups, setGroups] = useState(null)
  const mediaRef = useRef(null)
  const fileRef = useRef(null)

  const options = ['PUBLIC', 'CONNECTIONS', 'CUSTOM', 'PRIVATE'].map((value) => ({
    value,
    icon: VIS_ICONS[value],
    label: visibilityLabel(t, value),
    hint: t(`feed.visHint.${value}`),
  }))
  const CurrentIcon = VIS_ICONS[vis]
  const currentLabel =
    vis === 'GROUP' && group ? group.name : vis === 'CUSTOM' && viewers.length ? t('feed.selected', { n: viewers.length }) : visibilityLabel(t, vis)

  const media = files.filter((f) => isImage(f) || isVideo(f))
  const docs = files.filter((f) => !isImage(f) && !isVideo(f))
  const pendingLink = linkDraft?.trim() || ''
  const empty = (!post || post.kind === 'POST') && !text.trim() && files.length === 0 && links.length === 0 && !pendingLink

  const openPicker = () => {
    setPicker(true)
    if (!people) {
      api('/connections')
        .then((c) => setPeople(c.active.map((x) => x.user)))
        .catch(() => setPeople([]))
    }
    if (!groups) {
      api('/groups')
        .then(setGroups)
        .catch(() => setGroups([]))
    }
  }

  const addFiles = async (e) => {
    const list = [...(e.target.files || [])]
    e.target.value = ''
    const room = MAX_FILES - files.length - uploading
    if (list.length > room) toast(t('feed.maxFiles', { n: MAX_FILES }), 'error')
    for (const file of list.slice(0, Math.max(0, room))) {
      const video = file.type.startsWith('video/') || /\.(mp4|webm|mov|m4v)$/i.test(file.name)
      if (file.size > (video ? 100 : 20) * MB) {
        toast(`${file.name}: ${t('errors.file_too_large')}`, 'error')
        continue
      }
      setUploading((n) => n + 1)
      try {
        const f = await upload('/uploads/file', file)
        setFiles((s) => [...s, f])
      } catch (ex) {
        toast(`${file.name}: ${errorText(t, ex)}`, 'error')
      } finally {
        setUploading((n) => n - 1)
      }
    }
  }

  const removeFile = (url) => setFiles((s) => s.filter((f) => f.url !== url))

  const addLink = () => {
    if (!pendingLink) return
    const url = normalize(pendingLink)
    setLinks((s) => (s.includes(url) ? s : [...s, url].slice(0, MAX_LINKS)))
    setLinkDraft('')
  }

  const submit = async () => {
    if (empty || uploading > 0) return
    if (vis === 'CUSTOM' && viewers.length === 0) {
      toast(t('errors.no_viewers'), 'error')
      openPicker()
      return
    }
    setBusy(true)
    const body = {
      content: text,
      visibility: vis,
      viewerIds: vis === 'CUSTOM' ? viewers : [],
      groupId: vis === 'GROUP' ? group?.id : null,
      files: files.map(({ url, name, size }) => ({ url, name, size })),
      links: pendingLink && !links.includes(normalize(pendingLink)) ? [...links, normalize(pendingLink)] : links,
    }
    try {
      if (editing) {
        onSaved(await api(`/posts/${post.id}`, { method: 'PUT', body }))
        toast(t('feed.updated'))
        return
      }
      onPosted(await api('/posts', { method: 'POST', body }))
      setText('')
      setFiles([])
      setLinks([])
      setLinkDraft(null)
      toast(t('feed.posted'))
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setBusy(false)
    }
  }

  const choose = (value, g = null) => {
    setVis(value)
    setGroup(g)
  }

  return (
    <div className={editing ? 'composer composer-edit' : 'composer glass'}>
      <div className="composer-main">
        <Avatar user={user} size={40} />
        <AutoTextarea
          className="composer-input"
          value={text}
          onChange={setText}
          placeholder={t('feed.placeholder')}
          maxLength={5000}
          minRows={2}
        />
      </div>

      <AnimatePresence initial={false}>
        {(files.length > 0 || links.length > 0 || uploading > 0 || linkDraft !== null) && (
          <motion.div
            className="composer-attach"
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: 'auto' }}
            exit={{ opacity: 0, height: 0 }}
          >
            {(media.length > 0 || uploading > 0) && (
              <div className="thumbs">
                {media.map((f) => (
                  <div key={f.url} className="thumb">
                    {isVideo(f) ? (
                      <>
                        <video src={`${fileUrl(f.url)}#t=0.1`} muted playsInline preload="metadata" />
                        <span className="thumb-play">
                          <Play size={13} fill="currentColor" />
                        </span>
                      </>
                    ) : (
                      <img src={fileUrl(f.url)} alt="" />
                    )}
                    <button type="button" className="thumb-x" onClick={() => removeFile(f.url)} aria-label={t('common.remove')}>
                      <X size={13} />
                    </button>
                  </div>
                ))}
                {Array.from({ length: uploading }, (_, i) => (
                  <div key={`up${i}`} className="thumb thumb-busy">
                    <Spinner />
                  </div>
                ))}
              </div>
            )}
            {docs.length > 0 && (
              <div className="sub-files">
                {docs.map((f) => (
                  <span key={f.url} className="sub-file">
                    <FileIcon name={f.name} />
                    <span className="truncate">{f.name}</span>
                    <span className="meta">{fmtSize(f.size)}</span>
                    <button type="button" className="btn btn-ghost btn-icon btn-xs" onClick={() => removeFile(f.url)} aria-label={t('common.remove')}>
                      <X size={13} />
                    </button>
                  </span>
                ))}
              </div>
            )}
            {links.length > 0 && (
              <div className="sub-links">
                {links.map((l) => (
                  <span key={l} className="sub-link">
                    <Link2 size={15} />
                    <span className="truncate">{linkLabel(l)}</span>
                    <button type="button" className="btn btn-ghost btn-icon btn-xs" onClick={() => setLinks((s) => s.filter((x) => x !== l))} aria-label={t('common.remove')}>
                      <X size={13} />
                    </button>
                  </span>
                ))}
              </div>
            )}
            {linkDraft !== null && links.length < MAX_LINKS && (
              <div className="link-add">
                <span className="input-icon">
                  <Link2 size={16} />
                  <input
                    className="input input-sm"
                    value={linkDraft}
                    inputMode="url"
                    autoFocus
                    onChange={(e) => setLinkDraft(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') {
                        e.preventDefault()
                        addLink()
                      }
                      if (e.key === 'Escape') setLinkDraft(null)
                    }}
                    placeholder={t('feed.linkPh')}
                  />
                </span>
                <button type="button" className="btn btn-glass btn-sm" onClick={addLink} disabled={!pendingLink}>
                  <Plus size={15} />
                  {t('tasks.addLink')}
                </button>
              </div>
            )}
          </motion.div>
        )}
      </AnimatePresence>

      <div className="composer-bar">
        <div className="composer-tools">
          <button
            type="button"
            className="btn btn-ghost btn-icon btn-sm"
            onClick={() => mediaRef.current?.click()}
            title={t('feed.addMedia')}
            aria-label={t('feed.addMedia')}
          >
            <ImagePlus size={18} />
          </button>
          <button
            type="button"
            className="btn btn-ghost btn-icon btn-sm"
            onClick={() => fileRef.current?.click()}
            title={t('feed.addFile')}
            aria-label={t('feed.addFile')}
          >
            <Paperclip size={18} />
          </button>
          <button
            type="button"
            className={`btn btn-ghost btn-icon btn-sm ${linkDraft !== null ? 'on' : ''}`}
            onClick={() => setLinkDraft((v) => (v === null ? '' : null))}
            title={t('feed.addLink')}
            aria-label={t('feed.addLink')}
          >
            <Link2 size={18} />
          </button>
          <input ref={mediaRef} type="file" accept={MEDIA_ACCEPT} multiple hidden onChange={addFiles} />
          <input ref={fileRef} type="file" accept={FILE_ACCEPT} multiple hidden onChange={addFiles} />
          <button type="button" className="vis-btn" onClick={openPicker} aria-label={t('feed.whoCanSee')}>
            <CurrentIcon size={15} />
            <span>{currentLabel}</span>
            <ChevronDown size={14} />
          </button>
        </div>
        {editing ? (
          <button type="button" className="btn btn-primary btn-sm" onClick={submit} disabled={busy || uploading > 0 || empty}>
            {busy ? <Spinner /> : t('common.save')}
          </button>
        ) : (
          <button type="button" className="btn btn-primary btn-sm" onClick={submit} disabled={busy || uploading > 0 || empty}>
            {busy ? <Spinner /> : <Send size={15} />}
            <span>{t('feed.post')}</span>
          </button>
        )}
      </div>

      <Modal
        open={picker}
        onClose={() => setPicker(false)}
        title={t('feed.whoCanSee')}
        footer={
          <button type="button" className="btn btn-primary" onClick={() => setPicker(false)}>
            {t('common.done')}
          </button>
        }
      >
        <div className="vis-list">
          {options.map((o) => (
            <VisOption key={o.value} icon={o.icon} label={o.label} hint={o.hint} on={vis === o.value} onClick={() => choose(o.value)} />
          ))}
          {groups?.length > 0 && <div className="vis-section">{t('feed.groups')}</div>}
          {groups?.map((g) => (
            <VisOption
              key={`g${g.id}`}
              icon={Layers}
              label={g.name}
              hint={t('feed.visHint.GROUP')}
              on={vis === 'GROUP' && group?.id === g.id}
              onClick={() => choose('GROUP', g)}
            />
          ))}
        </div>

        <AnimatePresence initial={false}>
          {vis === 'CUSTOM' && (
            <motion.div
              className="pick-wrap"
              initial={{ opacity: 0, height: 0 }}
              animate={{ opacity: 1, height: 'auto' }}
              exit={{ opacity: 0, height: 0 }}
            >
              {people === null ? (
                <Skeletons n={2} height={54} />
              ) : people.length === 0 ? (
                <Empty compact icon={Users} title={t('feed.noConnections')} hint={t('feed.noConnectionsHint')} />
              ) : (
                <div className="pick-list">
                  {people.map((p) => {
                    const on = viewers.includes(p.id)
                    return (
                      <button
                        type="button"
                        key={p.id}
                        className={`pick ${on ? 'on' : ''}`}
                        onClick={() => setViewers((s) => (on ? s.filter((x) => x !== p.id) : [...s, p.id]))}
                      >
                        <Avatar user={p} size={34} />
                        <span className="pick-text">
                          <strong>{fullName(p)}</strong>
                          <span>{t(`roles.${p.role}`)}</span>
                        </span>
                        <span className="check">{on && <Check size={13} strokeWidth={3} />}</span>
                      </button>
                    )
                  })}
                </div>
              )}
            </motion.div>
          )}
        </AnimatePresence>
      </Modal>
    </div>
  )
}

function VisOption({ icon: Icon, label, hint, on, onClick }) {
  return (
    <button type="button" className={`vis-opt ${on ? 'on' : ''}`} onClick={onClick}>
      <span className="vis-ic">
        <Icon size={18} />
      </span>
      <span className="vis-text">
        <strong>{label}</strong>
        <span>{hint}</span>
      </span>
      <span className="radio" />
    </button>
  )
}
