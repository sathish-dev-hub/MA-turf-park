import { useState } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { Lock } from 'lucide-react'
import { useBookings } from '../../context/BookingContext.jsx'
import { useToast } from '../../context/ToastContext.jsx'
import { ApiError } from '../../lib/api.js'

export default function AdminLogin({ onLogin }) {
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
              <p className="mt-1 text-xs uppercase tracking-wider text-slate-500 dark:text-slate-400">Turf Control Center</p>
            </div>
          </div>
          <form onSubmit={submit} className="space-y-5">
            <div>
              <label className="mb-1.5 block text-sm font-medium">Mobile Number</label>
              <input
                value={username}
                onChange={(e) => setUsername(e.target.value.replace(/\D/g, '').slice(0, 10))}
                placeholder="10-digit mobile number"
                inputMode="numeric"
                autoComplete="username"
                className="w-full rounded-xl border border-slate-200 bg-white/70 px-4 py-3 outline-none focus:ring-2 focus:ring-royal-500 dark:border-white/10 dark:bg-white/5"
              />
            </div>
            <div>
              <label className="mb-1.5 block text-sm font-medium">Password</label>
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="********"
                autoComplete="current-password"
                className="w-full rounded-xl border border-slate-200 bg-white/70 px-4 py-3 outline-none focus:ring-2 focus:ring-royal-500 dark:border-white/10 dark:bg-white/5"
              />
            </div>
            <button type="submit" disabled={loading} className="btn-neon w-full disabled:opacity-60">
              {loading ? 'Signing in...' : 'Sign In'}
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
