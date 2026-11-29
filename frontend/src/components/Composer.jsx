import { useRef, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { Check, ChevronDown, Globe, ImagePlus, Lock, Send, UserCheck, Users, X } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { api, errorText, upload } from '../lib/api.js'
import { fullName } from '../lib/format.js'
import { useToast } from './Toast.jsx'
import Modal from './Modal.jsx'
import { AutoTextarea, Avatar, Empty, Skeletons, Spinner } from './ui.jsx'

export const VIS_ICONS = { PUBLIC: Globe, CONNECTIONS: Users, CUSTOM: UserCheck, PRIVATE: Lock }

export function visibilityLabel(t, value, role) {
  if (value === 'CONNECTIONS') return t(role === 'MENTOR' ? 'feed.vis.CONNECTIONS_MENTOR' : 'feed.vis.CONNECTIONS_MENTEE')
  return t(`feed.vis.${value}`)
}

export default function Composer({ onPosted }) {
  const { t } = useI18n()
  const { user } = useAuth()
  const toast = useToast()
  const [text, setText] = useState('')
  const [vis, setVis] = useState('PUBLIC')
  const [viewers, setViewers] = useState([])
  const [image, setImage] = useState(null)
  const [busy, setBusy] = useState(false)
  const [uploading, setUploading] = useState(false)
  const [picker, setPicker] = useState(false)
  const [people, setPeople] = useState(null)
  const fileRef = useRef(null)

  const options = ['PUBLIC', 'CONNECTIONS', 'CUSTOM', 'PRIVATE'].map((value) => ({
    value,
    icon: VIS_ICONS[value],
    label: visibilityLabel(t, value, user.role),
    hint: t(`feed.visHint.${value}`),
  }))
  const current = options.find((o) => o.value === vis)
  const CurrentIcon = current.icon

  const openPicker = () => {
    setPicker(true)
    if (!people) {
      api('/connections')
        .then((c) => setPeople(c.active.map((x) => x.user)))
        .catch(() => setPeople([]))
    }
  }

  const onFile = async (e) => {
    const file = e.target.files?.[0]
    e.target.value = ''
    if (!file) return
    setUploading(true)
    try {
      const res = await upload('/uploads/image', file)
      setImage(res.url)
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setUploading(false)
    }
  }

  const submit = async () => {
    if (!text.trim() && !image) return
    if (vis === 'CUSTOM' && viewers.length === 0) {
      toast(t('errors.no_viewers'), 'error')
      openPicker()
      return
    }
    setBusy(true)
    try {
      const post = await api('/posts', {
        method: 'POST',
        body: { content: text, visibility: vis, viewerIds: vis === 'CUSTOM' ? viewers : [], imageUrl: image },
      })
      onPosted(post)
      setText('')
      setImage(null)
      toast(t('feed.posted'))
    } catch (ex) {
      toast(errorText(t, ex), 'error')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="composer glass">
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

      <AnimatePresence>
        {image && (
          <motion.div
            className="composer-image"
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: 'auto' }}
            exit={{ opacity: 0, height: 0 }}
          >
            <img src={image} alt="" />
            <button type="button" className="btn btn-glass btn-icon btn-sm" onClick={() => setImage(null)} aria-label={t('common.remove')}>
              <X size={16} />
            </button>
          </motion.div>
        )}
      </AnimatePresence>

      <div className="composer-bar">
        <div className="row gap-6 min-w-0">
          <button
            type="button"
            className="btn btn-ghost btn-icon btn-sm"
            onClick={() => fileRef.current?.click()}
            disabled={uploading}
            title={t('feed.addPhoto')}
            aria-label={t('feed.addPhoto')}
          >
            {uploading ? <Spinner /> : <ImagePlus size={18} />}
          </button>
          <input ref={fileRef} type="file" accept="image/png,image/jpeg,image/webp,image/gif" hidden onChange={onFile} />
          <button type="button" className="vis-btn" onClick={openPicker} aria-label={t('feed.whoCanSee')}>
            <CurrentIcon size={15} />
            <span>{vis === 'CUSTOM' && viewers.length ? t('feed.selected', { n: viewers.length }) : current.label}</span>
            <ChevronDown size={14} />
          </button>
        </div>
        <button type="button" className="btn btn-primary btn-sm" onClick={submit} disabled={busy || (!text.trim() && !image)}>
          {busy ? <Spinner /> : <Send size={15} />}
          <span>{t('feed.post')}</span>
        </button>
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
            <button type="button" key={o.value} className={`vis-opt ${vis === o.value ? 'on' : ''}`} onClick={() => setVis(o.value)}>
              <span className="vis-ic">
                <o.icon size={18} />
              </span>
              <span className="vis-text">
                <strong>{o.label}</strong>
                <span>{o.hint}</span>
              </span>
              <span className="radio" />
            </button>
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
