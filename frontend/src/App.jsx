import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './auth.jsx'
import AppShell from './components/AppShell.jsx'
import { LogoMark } from './components/Logo.jsx'
import Landing from './pages/Landing.jsx'
import Auth from './pages/Auth.jsx'
import Forgot from './pages/Forgot.jsx'
import Feed from './pages/Feed.jsx'
import Tasks from './pages/Tasks.jsx'
import Events from './pages/Events.jsx'
import EventDetail from './pages/EventDetail.jsx'
import Track from './pages/Track.jsx'
import Chat from './pages/Chat.jsx'
import People from './pages/People.jsx'
import Profile from './pages/Profile.jsx'
import Settings from './pages/Settings.jsx'

export default function App() {
  const { user, ready } = useAuth()

  if (!ready) {
    return (
      <div className="splash">
        <LogoMark size={44} />
      </div>
    )
  }

  return (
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
  )
}
