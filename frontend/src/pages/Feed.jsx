import { useCallback, useEffect, useState } from 'react'
import { Link, useOutletContext } from 'react-router-dom'
import { AnimatePresence } from 'framer-motion'
import { ListChecks, MessagesSquare, Newspaper, UserPlus } from 'lucide-react'
import { useI18n } from '../i18n.jsx'
import { useAuth } from '../auth.jsx'
import { api, errorText } from '../lib/api.js'
import Composer from '../components/Composer.jsx'
import PostCard from '../components/PostCard.jsx'
import { useToast } from '../components/Toast.jsx'
import { Empty, PageHead, Segmented, Skeletons } from '../components/ui.jsx'

const PAGE = 20

export default function Feed() {
  const { t } = useI18n()
  const { user } = useAuth()
  const toast = useToast()
  const { summary } = useOutletContext()
  const [scope, setScope] = useState('all')
  const [posts, setPosts] = useState(null)
  const [page, setPage] = useState(0)
  const [more, setMore] = useState(false)
  const [loadingMore, setLoadingMore] = useState(false)

  const load = useCallback(
    async (p) => {
      const q = scope === 'mine' ? `&authorId=${user.id}` : ''
      const data = await api(`/posts?page=${p}${q}`)
      setPosts((prev) => (p === 0 ? data : [...(prev || []), ...data]))
      setMore(data.length === PAGE)
      setPage(p)
    },
    [scope, user.id],
  )

  useEffect(() => {
    setPosts(null)
    load(0).catch((e) => {
      setPosts([])
      toast(errorText(t, e), 'error')
    })
  }, [load]) // eslint-disable-line react-hooks/exhaustive-deps

  const loadMore = async () => {
    setLoadingMore(true)
    try {
      await load(page + 1)
    } catch (e) {
      toast(errorText(t, e), 'error')
    } finally {
      setLoadingMore(false)
    }
  }

  const mentor = user.role === 'MENTOR'
  const chips = [
    summary.openTasks > 0 && { to: '/app/tasks', icon: ListChecks, text: `${t(mentor ? 'tasks.toReview' : 'tasks.active')} · ${summary.openTasks}` },
    summary.unreadMessages > 0 && { to: '/app/chat', icon: MessagesSquare, text: `${t('nav.chat')} · ${summary.unreadMessages}` },
    summary.pendingRequests > 0 && { to: '/app/people', icon: UserPlus, text: `${t('people.requests')} · ${summary.pendingRequests}` },
  ].filter(Boolean)

  return (
    <>
      <PageHead title={t('feed.title')} subtitle={t('feed.subtitle')} />

      {chips.length > 0 && (
        <div className="chip-row">
          {chips.map((c) => (
            <Link key={c.to} to={c.to} className="chip chip-link">
              <c.icon size={13} />
              {c.text}
            </Link>
          ))}
        </div>
      )}

      <Composer onPosted={(p) => setPosts((s) => [p, ...(s || [])])} />

      <div className="toolbar">
        <Segmented
          id="feed-scope"
          size="sm"
          value={scope}
          onChange={setScope}
          options={[
            { value: 'all', label: t('feed.everything') },
            { value: 'mine', label: t('feed.mine') },
          ]}
        />
      </div>

      {posts === null ? (
        <Skeletons n={3} height={150} />
      ) : posts.length === 0 ? (
        <Empty icon={Newspaper} title={t('feed.empty')} hint={t('feed.emptyHint')} />
      ) : (
        <div className="stack">
          <AnimatePresence initial={false}>
            {posts.map((p) => (
              <PostCard
                key={p.id}
                post={p}
                onChange={(np) => setPosts((s) => s.map((x) => (x.id === np.id ? np : x)))}
                onDelete={() => setPosts((s) => s.filter((x) => x.id !== p.id))}
              />
            ))}
          </AnimatePresence>
        </div>
      )}

      {more && (
        <button type="button" className="btn btn-glass w-full mt-16" onClick={loadMore} disabled={loadingMore}>
          {t('common.loadMore')}
        </button>
      )}
    </>
  )
}
