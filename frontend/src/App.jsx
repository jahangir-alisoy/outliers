import { lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './auth.jsx'
import AppShell from './components/AppShell.jsx'
import { LogoMark } from './components/Logo.jsx'

const Landing = lazy(() => import('./pages/Landing.jsx'))
const Auth = lazy(() => import('./pages/Auth.jsx'))
const Forgot = lazy(() => import('./pages/Forgot.jsx'))
const Feed = lazy(() => import('./pages/Feed.jsx'))
const Tasks = lazy(() => import('./pages/Tasks.jsx'))
const Events = lazy(() => import('./pages/Events.jsx'))
const EventDetail = lazy(() => import('./pages/EventDetail.jsx'))
const Track = lazy(() => import('./pages/Track.jsx'))
const Chat = lazy(() => import('./pages/Chat.jsx'))
const People = lazy(() => import('./pages/People.jsx'))
const Profile = lazy(() => import('./pages/Profile.jsx'))
const Settings = lazy(() => import('./pages/Settings.jsx'))

function Splash() {
  return (
    <div className="splash">
      <LogoMark size={44} />
    </div>
  )
}

export default function App() {
  const { user, ready } = useAuth()

  if (!ready) return <Splash />

  return (
    <Suspense fallback={<Splash />}>
      <Routes>
        <Route path="/" element={<Landing />} />
        <Route path="/login" element={user ? <Navigate to="/app" replace /> : <Auth mode="login" />} />
        <Route path="/register" element={user ? <Navigate to="/app" replace /> : <Auth mode="register" />} />
        <Route path="/forgot" element={user ? <Navigate to="/app" replace /> : <Forgot />} />
        <Route path="/app" element={user ? <AppShell /> : <Navigate to="/login" replace />}>
          <Route index element={<Feed />} />
          <Route path="tasks" element={<Tasks />} />
          <Route path="events" element={<Events />} />
          <Route path="events/:id" element={<EventDetail />} />
          <Route path="track" element={<Track />} />
          <Route path="track/:id" element={<Track />} />
          <Route path="chat" element={<Chat />} />
          <Route path="chat/:id" element={<Chat />} />
          <Route path="people" element={<People />} />
          <Route path="u/:id" element={<Profile />} />
          <Route path="settings" element={<Settings />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Suspense>
  )
}
