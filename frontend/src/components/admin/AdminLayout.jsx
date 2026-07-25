import { createContext, useCallback, useContext, useMemo, useState } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import {
  LayoutDashboard,
  CalendarCheck,
  Ban,
  Trophy,
  Images,
  Bell,
  Users,
  Settings as SettingsIcon,
  RotateCcw,
  LogOut,
  Plus,
  Menu,
  X,
} from 'lucide-react'
import { useBookings } from '../../context/BookingContext.jsx'
import ThemeToggle from '../ThemeToggle.jsx'

// ---- Admin UI context -------------------------------------------------------
// Lets header actions (Refresh / Block Slot / Add Tournament) talk to whichever
// page is mounted without prop drilling. Pages subscribe to `refreshToken`.
const AdminUIContext = createContext(null)
export const useAdminUI = () => useContext(AdminUIContext) || { refreshToken: 0, triggerRefresh: () => {} }

const NAV = [
  { to: '/admin/dashboard', label: 'Dashboard', Icon: LayoutDashboard },
  { to: '/admin/bookings', label: 'Bookings', Icon: CalendarCheck },
  { to: '/admin/block-slots', label: 'Block Slots', Icon: Ban },
  { to: '/admin/tournaments', label: 'Tournaments', Icon: Trophy },
  { to: '/admin/gallery', label: 'Gallery', Icon: Images },
  { to: '/admin/notifications', label: 'Notifications', Icon: Bell },
  { to: '/admin/users', label: 'Users', Icon: Users },
  { to: '/admin/settings', label: 'Settings', Icon: SettingsIcon },
]

export default function AdminLayout() {
  const { logout, adminUser } = useBookings()
  const navigate = useNavigate()
  const [refreshToken, setRefreshToken] = useState(0)
  const [sidebarOpen, setSidebarOpen] = useState(false)

  const triggerRefresh = useCallback(() => setRefreshToken((t) => t + 1), [])
  const ctx = useMemo(() => ({ refreshToken, triggerRefresh }), [refreshToken, triggerRefresh])

  const handleLogout = () => {
    logout()
    navigate('/', { replace: true })
  }

  const NavItems = ({ onNavigate }) => (
    <nav className="flex flex-col gap-1">
      {NAV.map(({ to, label, Icon }) => (
        <NavLink
          key={to}
          to={to}
          onClick={onNavigate}
          className={({ isActive }) =>
            `flex items-center gap-3 rounded-xl px-4 py-3 text-sm font-medium transition-colors ${
              isActive
                ? 'bg-gradient-to-r from-royal-600 to-sky-accent text-white shadow-neon'
                : 'text-navy-900/80 hover:bg-royal-50 dark:text-slate-300 dark:hover:bg-white/5'
            }`
          }
        >
          <Icon className="h-5 w-5" /> {label}
        </NavLink>
      ))}
    </nav>
  )

  return (
    <AdminUIContext.Provider value={ctx}>
      <div className="min-h-screen bg-slate-50 dark:bg-navy-950">
        {/* Sidebar (desktop) */}
        <aside className="fixed inset-y-0 left-0 z-40 hidden w-64 flex-col border-r border-slate-200/60 bg-white/80 p-4 backdrop-blur-xl dark:border-white/10 dark:bg-navy-900/60 lg:flex">
          <div className="mb-6 flex items-center gap-3 px-2 pt-2">
            <img src="/images/logo-transparent.png" alt="MA Turf Park" className="h-11 w-11 rounded-full object-contain ring-2 ring-royal-500/40" />
            <div className="leading-tight">
              <p className="font-display text-sm font-extrabold">MA TURF</p>
              <p className="text-[10px] uppercase tracking-[0.2em] text-royal-600 dark:text-sky-accent">Control Center</p>
            </div>
          </div>
          <NavItems />
          <div className="mt-auto px-2 pt-4 text-xs text-slate-400">
            {adminUser?.username && <p className="truncate">Signed in as {adminUser.username}</p>}
          </div>
        </aside>

        {/* Mobile sidebar drawer */}
        {sidebarOpen && (
          <div className="fixed inset-0 z-50 lg:hidden">
            <div className="absolute inset-0 bg-navy-950/60 backdrop-blur-sm" onClick={() => setSidebarOpen(false)} />
            <aside className="absolute inset-y-0 left-0 w-72 bg-white p-4 dark:bg-navy-900">
              <div className="mb-6 flex items-center justify-between px-2 pt-2">
                <p className="font-display font-extrabold">MA TURF</p>
                <button onClick={() => setSidebarOpen(false)} className="grid h-9 w-9 place-items-center rounded-full hover:bg-slate-500/10">
                  <X className="h-5 w-5" />
                </button>
              </div>
              <NavItems onNavigate={() => setSidebarOpen(false)} />
            </aside>
          </div>
        )}

        {/* Main column */}
        <div className="lg:pl-64">
          <header className="sticky top-0 z-30 flex items-center justify-between gap-3 border-b border-slate-200/60 bg-white/80 px-4 py-3 backdrop-blur-xl dark:border-white/10 dark:bg-navy-900/60 sm:px-6">
            <div className="flex items-center gap-3">
              <button
                onClick={() => setSidebarOpen(true)}
                className="grid h-10 w-10 place-items-center rounded-full glass text-royal-600 dark:text-sky-accent lg:hidden"
                aria-label="Open menu"
              >
                <Menu className="h-5 w-5" />
              </button>
              <h1 className="font-display text-lg font-bold sm:text-xl">Admin Panel</h1>
            </div>
            <div className="flex items-center gap-2">
              <button
                onClick={triggerRefresh}
                className="inline-flex items-center gap-1.5 rounded-full border border-slate-200 px-3 py-2 text-sm font-medium text-royal-700 transition-colors hover:border-royal-400 dark:border-white/10 dark:text-sky-accent"
                title="Refresh"
              >
                <RotateCcw className="h-4 w-4" /> <span className="hidden sm:inline">Refresh</span>
              </button>
              <button
                onClick={() => navigate('/admin/block-slots', { state: { openNew: Date.now() } })}
                className="inline-flex items-center gap-1.5 rounded-full border border-slate-200 px-3 py-2 text-sm font-medium transition-colors hover:border-royal-400 dark:border-white/10"
                title="Block a slot"
              >
                <Ban className="h-4 w-4" /> <span className="hidden md:inline">Block Slot</span>
              </button>
              <button
                onClick={() => navigate('/admin/tournaments', { state: { openNew: Date.now() } })}
                className="inline-flex items-center gap-1.5 rounded-full bg-gradient-to-r from-royal-600 to-sky-accent px-3 py-2 text-sm font-semibold text-white shadow-neon"
                title="Add tournament"
              >
                <Plus className="h-4 w-4" /> <span className="hidden md:inline">Add Tournament</span>
              </button>
              <ThemeToggle />
              <button
                onClick={handleLogout}
                className="inline-flex items-center gap-1.5 rounded-full border border-slate-200 px-3 py-2 text-sm font-medium text-red-600 transition-colors hover:border-red-400 dark:border-white/10 dark:text-red-400"
                title="Logout"
              >
                <LogOut className="h-4 w-4" /> <span className="hidden sm:inline">Logout</span>
              </button>
            </div>
          </header>

          <main className="px-4 py-6 sm:px-6 lg:px-8">
            <Outlet />
          </main>
        </div>
      </div>
    </AdminUIContext.Provider>
  )
}
