import { Fragment, useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import { AnimatePresence, motion } from 'framer-motion'
import { ArrowUpRight, ChevronLeft, ChevronRight, Download, Link2, X } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { fileUrl } from '../lib/api.js'
import { fmtSize, linkLabel } from '../lib/format.js'
import { FileIcon } from './ui.jsx'

export const isImage = (f) => !!f.contentType?.startsWith('image/')
export const isVideo = (f) => !!f.contentType?.startsWith('video/')

const URL_RE = /(https?:\/\/[^\s<]+|www\.[^\s<]+)/gi

export function Linkify({ text }) {
  return text.split(URL_RE).map((part, i) => {
    if (i % 2 === 0) return part
    const [, url, tail] = part.match(/^(.*?)([.,!?;:)\]'"]*)$/)
    return (
      <Fragment key={i}>
        <a href={/^https?:/i.test(url) ? url : `https://${url}`} target="_blank" rel="noopener noreferrer" className="text-link">
          {url}
        </a>
        {tail}
      </Fragment>
    )
  })
}

export function Attachments({ files = [], links = [] }) {
  const images = files.filter(isImage)
  const videos = files.filter(isVideo)
  const docs = files.filter((f) => !isImage(f) && !isVideo(f))
  if (files.length === 0 && links.length === 0) return null
  return (
    <div className="post-attach">
      {images.length > 0 && <Gallery images={images} />}
      {videos.map((v) => (
        <video key={v.url} className="post-video" src={`${fileUrl(v.url)}#t=0.1`} controls preload="metadata" playsInline />
      ))}
      {docs.length > 0 && (
        <div className="sub-files">
          {docs.map((f) => (
            <a key={f.url} href={fileUrl(f.url)} download={f.name} target="_blank" rel="noopener noreferrer" className="sub-file">
              <FileIcon name={f.name} />
              <span className="truncate">{f.name}</span>
              <span className="meta">{fmtSize(f.size)}</span>
              <Download size={14} />
            </a>
          ))}
        </div>
      )}
      {links.length > 0 && (
        <div className="sub-links">
          {links.map((l) => (
            <a key={l} href={l} target="_blank" rel="noopener noreferrer" className="sub-link">
              <Link2 size={15} />
              <span className="truncate">{linkLabel(l)}</span>
              <ArrowUpRight size={14} />
            </a>
          ))}
        </div>
      )}
    </div>
  )
}

function Gallery({ images }) {
  const [open, setOpen] = useState(null)
  const shown = images.slice(0, 4)
  const extra = images.length - shown.length
  return (
    <>
      <div className={`gallery g-${shown.length}`}>
        {shown.map((f, i) => (
          <button type="button" key={f.url} onClick={() => setOpen(i)} aria-label={f.name}>
            <img src={fileUrl(f.url)} alt="" loading="lazy" decoding="async" />
            {i === shown.length - 1 && extra > 0 && <span className="gallery-more">+{extra}</span>}
          </button>
        ))}
      </div>
      <Lightbox items={images} index={open} onClose={() => setOpen(null)} />
    </>
  )
}

function Lightbox({ items, index, onClose }) {
  const { t } = useI18n()
  const [i, setI] = useState(0)
  const open = index !== null
  const many = items.length > 1
  const go = (d) => setI((x) => (x + d + items.length) % items.length)

  useEffect(() => {
    if (open) setI(index)
  }, [open, index])

  useEffect(() => {
    if (!open) return
    const onKey = (e) => {
      if (e.key === 'Escape') onClose()
      else if (e.key === 'ArrowRight') go(1)
      else if (e.key === 'ArrowLeft') go(-1)
    }
    const overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    window.addEventListener('keydown', onKey)
    return () => {
      document.body.style.overflow = overflow
      window.removeEventListener('keydown', onKey)
    }
  }, [open, items.length])

  const item = items[Math.min(i, items.length - 1)]

  return createPortal(
    <AnimatePresence>
      {open && item && (
        <motion.div className="lightbox" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} onClick={onClose}>
          <AnimatePresence mode="wait" initial={false}>
            <motion.img
              key={item.url}
              src={fileUrl(item.url)}
              alt=""
              initial={{ opacity: 0, scale: 0.97 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.18 }}
              drag={many ? 'x' : false}
              dragConstraints={{ left: 0, right: 0 }}
              dragElastic={0.5}
              onDragEnd={(_, info) => {
                if (info.offset.x < -60) go(1)
                else if (info.offset.x > 60) go(-1)
              }}
              onClick={(e) => e.stopPropagation()}
            />
          </AnimatePresence>
          <button type="button" className="lb-btn lb-close" onClick={onClose} aria-label={t('common.close')}>
            <X size={20} />
          </button>
          {many && (
            <>
              <button type="button" className="lb-btn lb-prev" onClick={(e) => (e.stopPropagation(), go(-1))} aria-label="Previous">
                <ChevronLeft size={22} />
              </button>
              <button type="button" className="lb-btn lb-next" onClick={(e) => (e.stopPropagation(), go(1))} aria-label="Next">
                <ChevronRight size={22} />
              </button>
              <span className="lb-count">
                {i + 1} / {items.length}
              </span>
            </>
          )}
        </motion.div>
      )}
    </AnimatePresence>,
    document.body,
  )
}
