import { useEffect, useMemo, useState } from 'react'
import {
  BarChart,
  Bar,
  PieChart,
  Pie,
  Cell,
  AreaChart,
  Area,
  XAxis,
  YAxis,
  Tooltip,
  ResponsiveContainer,
  CartesianGrid,
  Legend,
} from 'recharts'
import {
  IndianRupee,
  CalendarCheck,
  Trophy,
  Clock3,
  Trash2,
  CheckCircle2,
  XCircle,
  Ban,
  Hourglass,
  RotateCcw,
  LogOut,
  Lock,
} from 'lucide-react'
import { useNavigate, Navigate, useLocation } from 'react-router-dom'
import { useBookings } from '../context/BookingContext.jsx'
import { useToast } from '../context/ToastContext.jsx'
import { ApiError } from '../lib/api.js'
import { turfs, getTurfById, slotRangeLabel } from '../data/turfs'

const COLORS = ['#16A34A', '#A3E635', '#15803D', '#4ADE80']
const todayStr = () => new Date().toISOString().slice(0, 10)

export default function Admin() {
  const {
    isAdmin,
    login,
    logout,
    bookings,
    stats,
    adminLoading,
    loadAdminData,
    updateStatus,
    removeBooking,
  } = useBookings()
  const toast = useToast()
  const [turfFilter, setTurfFilter] = useState('all')
  const [statusFilter, setStatusFilter] = useState('all')

  useEffect(() => {
    if (isAdmin) loadAdminData()
  }, [isAdmin, loadAdminData])

  const active = bookings.filter((b) => b.status !== 'Cancelled' && b.status !== 'Rejected')
  const totalRevenue = active.reduce((sum, b) => sum + (b.amount || 0), 0)
  const todayMatches = active.filter((b) => b.date === todayStr())

  const s = stats || {}
  const statCards = [
    {
      icon: CalendarCheck,
      label: 'Total Bookings',
      value: s.total ?? bookings.length,
      tint: 'from-royal-600 to-sky-accent',
    },
    {
      icon: IndianRupee,
      label: 'Total Revenue',
      value: `₹${totalRevenue.toLocaleString('en-IN')}`,
      tint: 'from-emerald-500 to-teal-400',
    },
    {
      icon: Trophy,
      label: "Today's Matches",
      value: todayMatches.length,
      tint: 'from-amber-500 to-orange-400',
    },
    {
      icon: Clock3,
      label: 'Open Slots',
      value: s.availableSlots ?? '—',
      tint: 'from-fuchsia-500 to-purple-400',
    },
  ]

  const byTurf = useMemo(
    () =>
      turfs.map((t) => ({
        name: t.name.replace(' Arena', ''),
        bookings: active.filter((b) => b.turfId === t.id).length,
        revenue: active
          .filter((b) => b.turfId === t.id)
          .reduce((sum, b) => sum + (b.amount || 0), 0),
      })),
    [active],
  )

  const revenueTrend = useMemo(() => {
    const days = []
    for (let i = 6; i >= 0; i--) {
      const d = new Date()
      d.setDate(d.getDate() - i)
      const key = d.toISOString().slice(0, 10)
      const label = d.toLocaleDateString('en-IN', { weekday: 'short' })
      const revenue = active
        .filter((b) => b.date === key)
        .reduce((sum, b) => sum + (b.amount || 0), 0)
      days.push({ day: label, revenue })
    }
    return days
  }, [active])

  const filtered = bookings.filter(
    (b) =>
      (turfFilter === 'all' || b.turfId === turfFilter) &&
      (statusFilter === 'all' || b.status === statusFilter),
  )

  const handleStatus = async (id, value) => {
    try {
      await updateStatus(id, value)
      loadAdminData()
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not update status')
    }
  }

  const handleRemove = async (id) => {
    try {
      await removeBooking(id)
      loadAdminData()
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not delete booking')
    }
  }

  if (!isAdmin) return <AdminLogin onLogin={login} />

  return (
    <div className="pt-28 section-pad">
      <div className="container-max">
        <div className="flex flex-wrap items-end justify-between gap-4 mb-10">
          <div>
            <span className="chip mb-3">Admin Dashboard</span>
            <h1 className="font-display text-3xl sm:text-4xl font-extrabold mt-2">
              MA Turf Control Center
            </h1>
            <p className="text-slate-500 dark:text-slate-400 mt-1">
              Manage bookings, revenue and slot availability.
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button onClick={() => loadAdminData()} disabled={adminLoading} className="btn-outline py-2.5 px-5 text-sm">
              <RotateCcw className="h-4 w-4" /> {adminLoading ? 'Refreshing…' : 'Refresh'}
            </button>
            <button onClick={logout} className="btn-outline py-2.5 px-5 text-sm">
              <LogOut className="h-4 w-4" /> Logout
            </button>
          </div>
        </div>

        {/* Stat cards */}
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-5 mb-8">
          {statCards.map((c) => (
            <div key={c.label} className="glass rounded-3xl p-6 relative overflow-hidden">
              <div className={`absolute -right-6 -top-6 h-24 w-24 rounded-full bg-gradient-to-br ${c.tint} opacity-20 blur-xl`} />
              <div className={`grid h-12 w-12 place-items-center rounded-2xl bg-gradient-to-br ${c.tint} text-white shadow-neon`}>
                <c.icon className="h-6 w-6" />
              </div>
              <p className="mt-4 font-display text-3xl font-extrabold">{c.value}</p>
              <p className="text-sm text-slate-500 dark:text-slate-400">{c.label}</p>
            </div>
          ))}
        </div>

        {/* Charts */}
        <div className="grid lg:grid-cols-3 gap-6 mb-8">
          <div className="glass rounded-3xl p-6 lg:col-span-2">
            <h3 className="font-semibold mb-4">Revenue · Last 7 Days</h3>
            <ResponsiveContainer width="100%" height={260}>
              <AreaChart data={revenueTrend}>
                <defs>
                  <linearGradient id="rev" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#16A34A" stopOpacity={0.5} />
                    <stop offset="95%" stopColor="#A3E635" stopOpacity={0} />
                  </linearGradient>
                </defs>
                <CartesianGrid strokeDasharray="3 3" stroke="rgba(148,163,184,0.2)" />
                <XAxis dataKey="day" stroke="#94a3b8" fontSize={12} />
                <YAxis stroke="#94a3b8" fontSize={12} />
                <Tooltip
                  contentStyle={{
                    borderRadius: 12,
                    border: 'none',
                    boxShadow: '0 8px 24px rgba(4,18,10,0.15)',
                  }}
                  formatter={(v) => [`₹${v}`, 'Revenue']}
                />
                <Area type="monotone" dataKey="revenue" stroke="#16A34A" strokeWidth={3} fill="url(#rev)" />
              </AreaChart>
            </ResponsiveContainer>
          </div>

          <div className="glass rounded-3xl p-6">
            <h3 className="font-semibold mb-4">Bookings by Turf</h3>
            <ResponsiveContainer width="100%" height={260}>
              <PieChart>
                <Pie data={byTurf} dataKey="bookings" nameKey="name" innerRadius={55} outerRadius={90} paddingAngle={3}>
                  {byTurf.map((_, i) => (
                    <Cell key={i} fill={COLORS[i % COLORS.length]} />
                  ))}
                </Pie>
                <Tooltip contentStyle={{ borderRadius: 12, border: 'none' }} />
                <Legend iconType="circle" wrapperStyle={{ fontSize: 12 }} />
              </PieChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="glass rounded-3xl p-6 mb-8">
          <h3 className="font-semibold mb-4">Revenue by Turf</h3>
          <ResponsiveContainer width="100%" height={260}>
            <BarChart data={byTurf}>
              <CartesianGrid strokeDasharray="3 3" stroke="rgba(148,163,184,0.2)" />
              <XAxis dataKey="name" stroke="#94a3b8" fontSize={12} />
              <YAxis stroke="#94a3b8" fontSize={12} />
              <Tooltip contentStyle={{ borderRadius: 12, border: 'none' }} formatter={(v) => [`₹${v}`, 'Revenue']} />
              <Bar dataKey="revenue" radius={[8, 8, 0, 0]} fill="#16A34A" />
            </BarChart>
          </ResponsiveContainer>
        </div>

        {/* Bookings table */}
        <div className="glass rounded-3xl p-6">
          <div className="flex flex-wrap items-center justify-between gap-4 mb-5">
            <h3 className="font-semibold">All Bookings ({filtered.length})</h3>
            <div className="flex flex-wrap gap-3">
              <select
                value={turfFilter}
                onChange={(e) => setTurfFilter(e.target.value)}
                className="rounded-xl border border-slate-200 dark:border-white/10 bg-white/70 dark:bg-white/5 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-royal-500"
              >
                <option value="all" className="bg-white text-navy-900">All Turfs</option>
                {turfs.map((t) => (
                  <option key={t.id} value={t.id} className="bg-white text-navy-900">{t.name}</option>
                ))}
              </select>
              <select
                value={statusFilter}
                onChange={(e) => setStatusFilter(e.target.value)}
                className="rounded-xl border border-slate-200 dark:border-white/10 bg-white/70 dark:bg-white/5 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-royal-500"
              >
                <option value="all" className="bg-white text-navy-900">All Status</option>
                <option value="Confirmed" className="bg-white text-navy-900">Confirmed</option>
                <option value="Pending" className="bg-white text-navy-900">Pending</option>
                <option value="Rejected" className="bg-white text-navy-900">Rejected</option>
                <option value="Cancelled" className="bg-white text-navy-900">Cancelled</option>
              </select>
            </div>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-sm min-w-[760px]">
              <thead>
                <tr className="text-left text-slate-500 dark:text-slate-400 border-b border-slate-200/60 dark:border-white/10">
                  <th className="py-3 pr-4 font-medium">ID</th>
                  <th className="py-3 pr-4 font-medium">Customer</th>
                  <th className="py-3 pr-4 font-medium">Turf</th>
                  <th className="py-3 pr-4 font-medium">Date</th>
                  <th className="py-3 pr-4 font-medium">Time</th>
                  <th className="py-3 pr-4 font-medium">Amount</th>
                  <th className="py-3 pr-4 font-medium">Status</th>
                  <th className="py-3 font-medium text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {filtered.length === 0 && (
                  <tr>
                    <td colSpan={8} className="py-8 text-center text-slate-400">
                      No bookings match the filters.
                    </td>
                  </tr>
                )}
                {filtered.map((b) => (
                  <tr
                    key={b.id}
                    className="border-b border-slate-100 dark:border-white/5 hover:bg-royal-50/50 dark:hover:bg-white/5 transition-colors"
                  >
                    <td className="py-3 pr-4 font-mono text-xs font-bold text-royal-600 dark:text-sky-accent">{b.code || b.id}</td>
                    <td className="py-3 pr-4">
                      <p className="font-medium">{b.name}</p>
                      <p className="text-xs text-slate-400">{b.mobile}</p>
                    </td>
                    <td className="py-3 pr-4">{getTurfById(b.turfId)?.name || b.turfId}</td>
                    <td className="py-3 pr-4">{b.date}</td>
                    <td className="py-3 pr-4 whitespace-nowrap">{slotRangeLabel(b.time, b.hours || 1)}</td>
                    <td className="py-3 pr-4 font-semibold">₹{Number(b.amount || 0).toLocaleString('en-IN')}</td>
                    <td className="py-3 pr-4">
                      <StatusBadge status={b.status} />
                    </td>
                    <td className="py-3">
                      <div className="flex items-center justify-end gap-1.5">
                        <IconBtn title="Confirm" onClick={() => handleStatus(b.id, 'Confirmed')} className="text-green-500 hover:bg-green-500/10">
                          <CheckCircle2 className="h-4 w-4" />
                        </IconBtn>
                        <IconBtn title="Reject" onClick={() => handleStatus(b.id, 'Rejected')} className="text-orange-500 hover:bg-orange-500/10">
                          <Ban className="h-4 w-4" />
                        </IconBtn>
                        <IconBtn title="Cancel" onClick={() => handleStatus(b.id, 'Cancelled')} className="text-amber-500 hover:bg-amber-500/10">
                          <XCircle className="h-4 w-4" />
                        </IconBtn>
                        <IconBtn title="Delete" onClick={() => handleRemove(b.id)} className="text-red-500 hover:bg-red-500/10">
                          <Trash2 className="h-4 w-4" />
                        </IconBtn>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  )
}

function StatusBadge({ status }) {
  const map = {
    Confirmed: { cls: 'bg-green-500/15 text-green-600 dark:text-green-400', Icon: CheckCircle2 },
    Pending: { cls: 'bg-amber-500/15 text-amber-600 dark:text-amber-400', Icon: Hourglass },
    Rejected: { cls: 'bg-orange-500/15 text-orange-600 dark:text-orange-400', Icon: Ban },
    Cancelled: { cls: 'bg-red-500/15 text-red-600 dark:text-red-400', Icon: XCircle },
  }
  const { cls, Icon } = map[status] || map.Pending
  return (
    <span className={`inline-flex items-center gap-1 rounded-full px-2.5 py-1 text-xs font-medium ${cls}`}>
      <Icon className="h-3.5 w-3.5" /> {status}
    </span>
  )
}

function IconBtn({ children, onClick, title, className = '' }) {
  return (
    <button
      title={title}
      onClick={onClick}
      className={`grid h-8 w-8 place-items-center rounded-lg transition-colors ${className}`}
    >
      {children}
    </button>
  )
}

function AdminLogin({ onLogin }) {
  const toast = useToast()
  const navigate = useNavigate()
  const location = useLocation()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [loading, setLoading] = useState(false)

  const submit = async (e) => {
    e.preventDefault()
    setLoading(true)
    try {
      await onLogin(username.trim(), password)
      toast.success('Welcome back!')
      // Role-based landing: return to the requested admin page (default dashboard).
      const dest = location.state?.from || '/admin/dashboard'
      navigate(dest, { replace: true })
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Login failed')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="pt-28 section-pad">
      <div className="container-max flex min-h-[55vh] items-center justify-center">
        <div className="glass-strong w-full max-w-md rounded-3xl p-8">
          <div className="mb-6 flex items-center gap-3">
            <span className="grid h-12 w-12 place-items-center rounded-2xl bg-gradient-to-br from-royal-600 to-sky-accent text-white shadow-neon">
              <Lock className="h-6 w-6" />
            </span>
            <div>
              <h1 className="font-display text-2xl font-bold leading-none">Admin Login</h1>
              <p className="mt-1 text-xs uppercase tracking-wider text-slate-500 dark:text-slate-400">
                Turf Control Center
              </p>
            </div>
          </div>
          <form onSubmit={submit} className="space-y-5">
            <div>
              <label className="block text-sm font-medium mb-1.5">Mobile Number</label>
              <input
                value={username}
                onChange={(e) => setUsername(e.target.value.replace(/\D/g, '').slice(0, 10))}
                placeholder="10-digit mobile number"
                inputMode="numeric"
                autoComplete="username"
                className="w-full rounded-xl border border-slate-200 dark:border-white/10 bg-white/70 dark:bg-white/5 px-4 py-3 outline-none focus:ring-2 focus:ring-royal-500"
              />
            </div>
            <div>
              <label className="block text-sm font-medium mb-1.5">Password</label>
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                autoComplete="current-password"
                className="w-full rounded-xl border border-slate-200 dark:border-white/10 bg-white/70 dark:bg-white/5 px-4 py-3 outline-none focus:ring-2 focus:ring-royal-500"
              />
            </div>
            <button type="submit" disabled={loading} className="btn-neon w-full disabled:opacity-60">
              {loading ? 'Signing in…' : 'Sign In'}
            </button>
          </form>
        </div>
      </div>
    </div>
  )
}

/**
 * Route for /admin/login. Shows the admin login form, but if a session is
 * already active it skips straight to the dashboard.
 */
export function AdminLoginRoute() {
  const { isAdmin, login } = useBookings()
  if (isAdmin) return <Navigate to="/admin/dashboard" replace />
  return <AdminLogin onLogin={login} />
}
