import { useEffect } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  User,
  Phone,
  BadgeCheck,
  LogOut,
  CalendarCheck,
  CalendarClock,
  ShieldAlert,
} from 'lucide-react'
import SectionHeading from '../components/SectionHeading.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import { useToast } from '../context/ToastContext.jsx'

export default function Profile() {
  const navigate = useNavigate()
  const { isAuthenticated, user, logout } = useAuth()
  const toast = useToast()

  useEffect(() => {
    if (!isAuthenticated) navigate('/login', { replace: true, state: { from: '/profile' } })
  }, [isAuthenticated, navigate])

  if (!isAuthenticated || !user) return null

  const handleLogout = () => {
    logout()
    toast.success('You have been logged out.')
    navigate('/', { replace: true })
  }

  const initial = (user.fullName || 'U').charAt(0).toUpperCase()

  const rows = [
    { icon: User, label: 'Full Name', value: user.fullName },
    { icon: Phone, label: 'Mobile Number', value: user.mobileNumber },
  ]

  return (
    <div className="pt-28 section-pad">
      <div className="container-max max-w-3xl">
        <SectionHeading
          eyebrow="My Account"
          title="Profile"
          subtitle="Manage your MA Turf Park account details."
        />

        <div className="glass-strong rounded-3xl p-8">
          {/* Header */}
          <div className="flex flex-col sm:flex-row items-center gap-5 text-center sm:text-left">
            <span className="grid h-20 w-20 shrink-0 place-items-center rounded-full bg-gradient-to-br from-royal-600 to-sky-accent text-white font-display text-3xl font-extrabold shadow-neon">
              {initial}
            </span>
            <div>
              <h3 className="font-display text-2xl font-bold">{user.fullName}</h3>
              <p className="text-sm text-slate-500 dark:text-slate-400">{user.mobileNumber}</p>
              <span
                className={`mt-2 inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-medium ${
                  user.mobileVerified
                    ? 'bg-green-500/15 text-green-600 dark:text-green-400'
                    : 'bg-amber-500/15 text-amber-600 dark:text-amber-400'
                }`}
              >
                {user.mobileVerified ? (
                  <>
                    <BadgeCheck className="h-3.5 w-3.5" /> Mobile Verified
                  </>
                ) : (
                  <>
                    <ShieldAlert className="h-3.5 w-3.5" /> Not Verified
                  </>
                )}
              </span>
            </div>
          </div>

          {/* Details */}
          <div className="mt-8 grid gap-3 sm:grid-cols-2">
            {rows.map((r) => (
              <div
                key={r.label}
                className="flex items-center gap-3 rounded-2xl border border-slate-200 dark:border-white/10 bg-white/60 dark:bg-white/5 p-4"
              >
                <span className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-gradient-to-br from-royal-600 to-sky-accent text-white">
                  <r.icon className="h-5 w-5" />
                </span>
                <div className="min-w-0">
                  <p className="text-[11px] uppercase tracking-wider text-slate-400">{r.label}</p>
                  <p className="truncate font-medium">{r.value || '—'}</p>
                </div>
              </div>
            ))}
          </div>

          {/* Actions */}
          <div className="mt-8 flex flex-col sm:flex-row gap-3">
            <Link to="/booking" className="btn-neon flex-1">
              <CalendarCheck className="h-5 w-5" /> Book a Slot
            </Link>
            <Link to="/my-bookings" className="btn-outline flex-1">
              <CalendarClock className="h-5 w-5" /> My Bookings
            </Link>
            <button onClick={handleLogout} className="btn-outline flex-1">
              <LogOut className="h-5 w-5" /> Logout
            </button>
          </div>
        </div>
      </div>
    </div>
  )
}
