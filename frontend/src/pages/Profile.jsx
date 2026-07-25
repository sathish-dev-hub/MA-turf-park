import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  BadgeCheck,
  ShieldAlert,
  LogOut,
  KeyRound,
  Pencil,
  CalendarCheck,
  CalendarClock,
  CalendarDays,
  Hourglass,
} from 'lucide-react'
import SectionHeading from '../components/SectionHeading.jsx'
import EditProfileModal from '../components/EditProfileModal.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import { useToast } from '../context/ToastContext.jsx'
import { getProfile } from '../services/profileService.js'
import { mediaUrl } from '../lib/api.js'
import { formatDate } from '../lib/whatsapp.js'

export default function Profile() {
  const navigate = useNavigate()
  const { isAuthenticated, token, user, updateUser, logout } = useAuth()
  const toast = useToast()
  const [profile, setProfile] = useState(null)
  const [editing, setEditing] = useState(false)

  useEffect(() => {
    if (!isAuthenticated) navigate('/login', { replace: true, state: { from: '/profile' } })
  }, [isAuthenticated, navigate])

  const syncUser = useCallback(
    (p) => {
      if (!p) return
      updateUser({
        fullName: p.fullName,
        mobileNumber: p.mobileNumber,
        mobileVerified: p.mobileVerified,
        profileImageId: p.profileImageId,
      })
    },
    [updateUser],
  )

  const load = useCallback(async () => {
    if (!token) return
    try {
      const p = await getProfile(token)
      setProfile(p)
      syncUser(p)
    } catch {
      // Fall back to the cached session user if the profile fetch fails.
    }
  }, [token, syncUser])

  useEffect(() => {
    load()
  }, [load])

  if (!isAuthenticated || !user) return null

  const view = profile || {
    fullName: user.fullName,
    mobileNumber: user.mobileNumber,
    mobileVerified: user.mobileVerified,
    profileImageId: user.profileImageId,
  }
  const initial = (view.fullName || 'U').charAt(0).toUpperCase()
  const photo = view.profileImageId ? mediaUrl(view.profileImageId) : null

  const handleLogout = () => {
    logout()
    toast.success('You have been logged out.')
    navigate('/', { replace: true })
  }

  const stats = [
    { icon: CalendarCheck, label: 'Total Bookings', value: profile?.totalBookings ?? '\u2014' },
    { icon: Hourglass, label: 'Upcoming', value: profile?.upcomingBookings ?? '\u2014' },
    { icon: CalendarDays, label: 'Last Booking', value: profile?.lastBookingDate ? formatDate(profile.lastBookingDate) : '\u2014' },
  ]

  return (
    <div className="pt-28 section-pad">
      <div className="container-max max-w-3xl">
        <SectionHeading eyebrow="My Account" title="Profile" subtitle="Manage your MA Turf Park account details." />

        <div className="glass-strong rounded-3xl p-8">
          {/* Header */}
          <div className="flex flex-col items-center gap-5 text-center sm:flex-row sm:text-left">
            {photo ? (
              <img src={photo} alt={view.fullName} className="h-20 w-20 shrink-0 rounded-full object-cover ring-2 ring-royal-500/40" />
            ) : (
              <span className="grid h-20 w-20 shrink-0 place-items-center rounded-full bg-gradient-to-br from-royal-600 to-sky-accent font-display text-3xl font-extrabold text-white shadow-neon">
                {initial}
              </span>
            )}
            <div className="flex-1">
              <h3 className="font-display text-2xl font-bold">{view.fullName}</h3>
              <p className="text-sm text-slate-500 dark:text-slate-400">{view.mobileNumber}</p>
              <span
                className={`mt-2 inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-medium ${
                  view.mobileVerified ? 'bg-green-500/15 text-green-600 dark:text-green-400' : 'bg-amber-500/15 text-amber-600 dark:text-amber-400'
                }`}
              >
                {view.mobileVerified ? (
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
            <button onClick={() => setEditing(true)} className="btn-neon py-2.5 px-5 text-sm">
              <Pencil className="h-4 w-4" /> Edit Profile
            </button>
          </div>

          {/* Stats */}
          <div className="mt-8 grid grid-cols-1 gap-3 sm:grid-cols-3">
            {stats.map((s) => (
              <div key={s.label} className="flex items-center gap-3 rounded-2xl border border-slate-200 bg-white/60 p-4 dark:border-white/10 dark:bg-white/5">
                <span className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-gradient-to-br from-royal-600 to-sky-accent text-white">
                  <s.icon className="h-5 w-5" />
                </span>
                <div className="min-w-0">
                  <p className="text-[11px] uppercase tracking-wider text-slate-400">{s.label}</p>
                  <p className="truncate font-semibold">{s.value}</p>
                </div>
              </div>
            ))}
          </div>

          {profile?.memberSince && (
            <p className="mt-4 text-center text-xs text-slate-400 sm:text-left">
              Member since {formatDate(profile.memberSince.slice(0, 10))}
            </p>
          )}

          {/* Actions */}
          <div className="mt-8 flex flex-col gap-3 sm:flex-row">
            <Link to="/my-bookings" className="btn-outline flex-1">
              <CalendarClock className="h-5 w-5" /> My Bookings
            </Link>
            <Link to="/forgot-password" className="btn-outline flex-1">
              <KeyRound className="h-5 w-5" /> Change Password
            </Link>
            <button onClick={handleLogout} className="btn-outline flex-1">
              <LogOut className="h-5 w-5" /> Logout
            </button>
          </div>
        </div>
      </div>

      <EditProfileModal
        open={editing}
        onClose={() => setEditing(false)}
        token={token}
        profile={view}
        onSaved={(updated) => {
          setProfile(updated)
          syncUser(updated)
        }}
      />
    </div>
  )
}
