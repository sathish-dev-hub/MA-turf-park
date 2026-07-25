import { useEffect, useMemo } from 'react'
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
import { IndianRupee, CalendarCheck, CalendarDays, Hourglass, CheckCircle2, Clock3 } from 'lucide-react'
import { useBookings } from '../../context/BookingContext.jsx'
import { useAdminUI } from '../../components/admin/AdminLayout.jsx'
import { turfs } from '../../data/turfs'

const COLORS = ['#16A34A', '#A3E635', '#15803D', '#4ADE80']
const inr = (n) => `\u20B9${Number(n || 0).toLocaleString('en-IN')}`

export default function Dashboard() {
  const { bookings, stats, loadAdminData } = useBookings()
  const { refreshToken } = useAdminUI()

  useEffect(() => {
    loadAdminData()
  }, [loadAdminData, refreshToken])

  const active = bookings.filter((b) => b.status !== 'Cancelled' && b.status !== 'Rejected')
  const s = stats || {}

  const statCards = [
    { icon: CalendarCheck, label: 'Total Bookings', value: s.total ?? bookings.length, tint: 'from-royal-600 to-sky-accent' },
    { icon: IndianRupee, label: "Today's Revenue", value: inr(s.todayRevenue), tint: 'from-emerald-500 to-teal-400' },
    { icon: CalendarDays, label: 'Weekly Revenue', value: inr(s.weeklyRevenue?.totalRevenue), tint: 'from-sky-500 to-indigo-400' },
    { icon: Hourglass, label: 'Pending', value: s.pending ?? 0, tint: 'from-amber-500 to-orange-400' },
    { icon: CheckCircle2, label: 'Confirmed', value: s.confirmed ?? 0, tint: 'from-green-500 to-lime-400' },
    { icon: Clock3, label: 'Open Slots', value: s.availableSlots ?? '\u2014', tint: 'from-fuchsia-500 to-purple-400' },
  ]

  const byTurf = useMemo(
    () =>
      turfs.map((t) => ({
        name: t.name.replace(' Arena', ''),
        bookings: active.filter((b) => b.turfId === t.id).length,
        revenue: active.filter((b) => b.turfId === t.id).reduce((sum, b) => sum + (b.amount || 0), 0),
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
      const revenue = active.filter((b) => b.date === key).reduce((sum, b) => sum + (b.amount || 0), 0)
      days.push({ day: label, revenue })
    }
    return days
  }, [active])

  return (
    <div className="space-y-8">
      <div className="grid grid-cols-2 gap-4 sm:gap-5 lg:grid-cols-3 xl:grid-cols-6">
        {statCards.map((c) => (
          <div key={c.label} className="glass relative overflow-hidden rounded-3xl p-5">
            <div className={`absolute -right-6 -top-6 h-24 w-24 rounded-full bg-gradient-to-br ${c.tint} opacity-20 blur-xl`} />
            <div className={`grid h-11 w-11 place-items-center rounded-2xl bg-gradient-to-br ${c.tint} text-white shadow-neon`}>
              <c.icon className="h-5 w-5" />
            </div>
            <p className="mt-4 font-display text-2xl font-extrabold">{c.value}</p>
            <p className="text-xs text-slate-500 dark:text-slate-400">{c.label}</p>
          </div>
        ))}
      </div>

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="glass rounded-3xl p-6 lg:col-span-2">
          <h3 className="mb-4 font-semibold">Revenue - Last 7 Days</h3>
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
              <Tooltip contentStyle={{ borderRadius: 12, border: 'none' }} formatter={(v) => [inr(v), 'Revenue']} />
              <Area type="monotone" dataKey="revenue" stroke="#16A34A" strokeWidth={3} fill="url(#rev)" />
            </AreaChart>
          </ResponsiveContainer>
        </div>

        <div className="glass rounded-3xl p-6">
          <h3 className="mb-4 font-semibold">Bookings by Turf</h3>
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

      <div className="glass rounded-3xl p-6">
        <h3 className="mb-4 font-semibold">Revenue by Turf</h3>
        <ResponsiveContainer width="100%" height={260}>
          <BarChart data={byTurf}>
            <CartesianGrid strokeDasharray="3 3" stroke="rgba(148,163,184,0.2)" />
            <XAxis dataKey="name" stroke="#94a3b8" fontSize={12} />
            <YAxis stroke="#94a3b8" fontSize={12} />
            <Tooltip contentStyle={{ borderRadius: 12, border: 'none' }} formatter={(v) => [inr(v), 'Revenue']} />
            <Bar dataKey="revenue" radius={[8, 8, 0, 0]} fill="#16A34A" />
          </BarChart>
        </ResponsiveContainer>
      </div>
    </div>
  )
}
