import { useEffect, useRef, useState } from 'react'
import { NavLink, Link, useNavigate, useLocation } from 'react-router-dom'
import {
  Menu,
  X,
  CalendarCheck,
  CalendarClock,
  LayoutDashboard,
  History,
  UserCog,
  KeyRound,
  LogOut,
  LogIn,
  ChevronDown,
} from 'lucide-react'
import ThemeToggle from './ThemeToggle.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import { mediaUrl } from '../lib/api.js'

// Public links shown to every role. Admin has its own separate area (/admin)
// and is intentionally NOT surfaced here.
const LINKS = [
  { to: '/', label: 'Home' },
  { to: '/gallery', label: 'Gallery' },
  { to: '/booking', label: 'Booking' },
  { to: '/contact', label: 'Contact' },
]

// USER profile dropdown (role-scoped account actions only — no admin items).
const PROFILE_MENU = [
  { to: '/dashboard', label: 'My Dashboard', Icon: LayoutDashboard },
  { to: '/my-bookings', label: 'My Bookings', Icon: CalendarClock },
  { to: '/booking-history', label: 'Booking History', Icon: History },
  { to: '/profile', label: 'Edit Profile', Icon: UserCog },
  { to: '/forgot-password', label: 'Change Password', Icon: KeyRound },
]

export default function Navbar() {
  const [scrolled, setScrolled] = useState(false)
  const [open, setOpen] = useState(false)
  const [menuOpen, setMenuOpen] = useState(false)
  const { isAuthenticated, user, logout } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const menuRef = useRef(null)

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 20)
    onScroll()
    window.addEventListener('scroll', onScroll)
    return () => window.removeEventListener('scroll', onScroll)
  }, [])

  useEffect(() => {
    document.body.style.overflow = open ? 'hidden' : ''
    return () => (document.body.style.overflow = '')
  }, [open])

  // Close the profile dropdown on outside click and on route change.
  useEffect(() => setMenuOpen(false), [location.pathname])
  useEffect(() => {
    const onClick = (e) => {
      if (menuRef.current && !menuRef.current.contains(e.target)) setMenuOpen(false)
    }
    document.addEventListener('mousedown', onClick)
    return () => document.removeEventListener('mousedown', onClick)
  }, [])

  const initial = (user?.fullName || 'U').charAt(0).toUpperCase()
  const avatarUrl = user?.profileImageId ? mediaUrl(user.profileImageId) : null

  const handleLogout = () => {
    logout()
    setMenuOpen(false)
    setOpen(false)
    navigate('/', { replace: true })
  }

  return (
    <header
      className={`fixed top-0 inset-x-0 z-50 transition-all duration-300 ${
        scrolled ? 'glass-strong shadow-lg py-2' : 'bg-transparent py-4'
      }`}
    >
      <nav className="container-max flex items-center justify-between px-5 sm:px-8 lg:px-16">
        <Link to="/" className="flex items-center gap-3 group" onClick={() => setOpen(false)}>
          <img
            src="/images/logo-transparent.png"
            alt="MA Turf Park"
            className="h-12 w-12 rounded-full object-contain ring-2 ring-royal-500/40 transition-transform duration-300 group-hover:scale-105"
          />
          <span className="hidden sm:flex flex-col leading-tight">
            <span className="font-display font-extrabold text-base text-navy-900 dark:text-white tracking-wide">
              MA TURF
            </span>
            <span className="text-[11px] uppercase tracking-[0.25em] text-royal-600 dark:text-sky-accent">
              Turf Park
            </span>
          </span>
        </Link>

        <div className="hidden lg:flex items-center gap-1">
          {LINKS.map((l) => (
            <NavLink
              key={l.to}
              to={l.to}
              className={({ isActive }) =>
                `px-4 py-2 rounded-full text-sm font-medium transition-all duration-200 ${
                  isActive
                    ? 'text-white bg-gradient-to-r from-royal-600 to-sky-accent shadow-neon'
                    : 'text-navy-900/80 hover:text-royal-600 dark:text-slate-200 dark:hover:text-sky-accent'
                }`
              }
            >
              {l.label}
            </NavLink>
          ))}
          {isAuthenticated && (
            <NavLink
              to="/my-bookings"
              className={({ isActive }) =>
                `px-4 py-2 rounded-full text-sm font-medium transition-all duration-200 ${
                  isActive
                    ? 'text-white bg-gradient-to-r from-royal-600 to-sky-accent shadow-neon'
                    : 'text-navy-900/80 hover:text-royal-600 dark:text-slate-200 dark:hover:text-sky-accent'
                }`
              }
            >
              My Bookings
            </NavLink>
          )}
        </div>

        <div className="flex items-center gap-3">
          <ThemeToggle />

          {isAuthenticated ? (
            <div className="relative hidden sm:block" ref={menuRef}>
              <button
                onClick={() => setMenuOpen((o) => !o)}
                className="flex items-center gap-1.5 rounded-full pl-1 pr-2 py-1 transition-colors hover:bg-royal-50 dark:hover:bg-white/5"
                aria-haspopup="menu"
                aria-expanded={menuOpen}
              >
                {avatarUrl ? (
                  <img src={avatarUrl} alt={user?.fullName || 'Profile'} className="h-9 w-9 rounded-full object-cover ring-2 ring-royal-500/40" />
                ) : (
                  <span className="grid h-9 w-9 place-items-center rounded-full bg-gradient-to-br from-royal-600 to-sky-accent text-white font-bold shadow-neon">
                    {initial}
                  </span>
                )}
                <ChevronDown className={`h-4 w-4 text-slate-400 transition-transform ${menuOpen ? 'rotate-180' : ''}`} />
              </button>

              {menuOpen && (
                <div className="absolute right-0 mt-2 w-60 origin-top-right rounded-2xl glass-strong shadow-xl p-2 animate-fadeIn">
                  <div className="px-3 py-2">
                    <p className="font-semibold truncate">{user?.fullName || 'Player'}</p>
                    <p className="text-xs text-slate-500 dark:text-slate-400 truncate">{user?.mobileNumber}</p>
                  </div>
                  <div className="my-1 h-px bg-slate-200/60 dark:bg-white/10" />
                  {PROFILE_MENU.map((item) => (
                    <Link
                      key={item.to}
                      to={item.to}
                      onClick={() => setMenuOpen(false)}
                      className="flex items-center gap-2.5 rounded-xl px-3 py-2.5 text-sm font-medium text-navy-900 dark:text-slate-200 hover:bg-royal-50 dark:hover:bg-white/5"
                    >
                      <item.Icon className="h-4 w-4 text-royal-500" /> {item.label}
                    </Link>
                  ))}
                  <div className="my-1 h-px bg-slate-200/60 dark:bg-white/10" />
                  <button
                    onClick={handleLogout}
                    className="flex w-full items-center gap-2.5 rounded-xl px-3 py-2.5 text-sm font-medium text-red-600 dark:text-red-400 hover:bg-red-500/10"
                  >
                    <LogOut className="h-4 w-4" /> Logout
                  </button>
                </div>
              )}
            </div>
          ) : (
            <Link
              to="/login"
              className="hidden sm:inline-flex items-center gap-1.5 rounded-full border border-royal-200 dark:border-white/10 px-4 py-2 text-sm font-medium text-royal-700 dark:text-sky-accent hover:border-royal-400 transition-all"
            >
              <LogIn className="h-4 w-4" /> Login
            </Link>
          )}

          <Link to="/booking" className="btn-neon hidden sm:inline-flex py-2.5 px-5 text-sm">
            <CalendarCheck className="h-4 w-4" />
            Book Now
          </Link>
          <button
            className="lg:hidden inline-flex h-10 w-10 items-center justify-center rounded-full glass text-royal-600 dark:text-sky-accent"
            onClick={() => setOpen((o) => !o)}
            aria-label="Toggle menu"
          >
            {open ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>
      </nav>

      {/* Mobile menu */}
      <div
        className={`lg:hidden overflow-hidden transition-all duration-300 ${
          open ? 'max-h-[40rem] mt-2' : 'max-h-0'
        }`}
      >
        <div className="glass-strong mx-4 rounded-2xl p-4 flex flex-col gap-1">
          {LINKS.map((l) => (
            <NavLink
              key={l.to}
              to={l.to}
              onClick={() => setOpen(false)}
              className={({ isActive }) =>
                `px-4 py-3 rounded-xl font-medium transition-all ${
                  isActive
                    ? 'text-white bg-gradient-to-r from-royal-600 to-sky-accent'
                    : 'text-navy-900 dark:text-slate-200 hover:bg-royal-50 dark:hover:bg-white/5'
                }`
              }
            >
              {l.label}
            </NavLink>
          ))}

          {isAuthenticated ? (
            <>
              <div className="my-1 h-px bg-slate-200/60 dark:bg-white/10" />
              <div className="px-4 py-1">
                <p className="font-semibold truncate">{user?.fullName || 'Player'}</p>
                <p className="text-xs text-slate-500 dark:text-slate-400 truncate">{user?.mobileNumber}</p>
              </div>
              {PROFILE_MENU.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  onClick={() => setOpen(false)}
                  className={({ isActive }) =>
                    `px-4 py-3 rounded-xl font-medium transition-all flex items-center gap-2 ${
                      isActive
                        ? 'text-white bg-gradient-to-r from-royal-600 to-sky-accent'
                        : 'text-navy-900 dark:text-slate-200 hover:bg-royal-50 dark:hover:bg-white/5'
                    }`
                  }
                >
                  <item.Icon className="h-4 w-4" /> {item.label}
                </NavLink>
              ))}
              <button
                onClick={handleLogout}
                className="px-4 py-3 rounded-xl font-medium text-red-600 dark:text-red-400 hover:bg-red-500/10 flex items-center gap-2 text-left"
              >
                <LogOut className="h-4 w-4" /> Logout
              </button>
            </>
          ) : (
            <NavLink
              to="/login"
              onClick={() => setOpen(false)}
              className="px-4 py-3 rounded-xl font-medium text-navy-900 dark:text-slate-200 hover:bg-royal-50 dark:hover:bg-white/5 flex items-center gap-2"
            >
              <LogIn className="h-4 w-4" /> Login / Register
            </NavLink>
          )}

          <Link to="/booking" onClick={() => setOpen(false)} className="btn-neon mt-2 w-full">
            <CalendarCheck className="h-4 w-4" />
            Book Now
          </Link>
        </div>
      </div>
    </header>
  )
}
