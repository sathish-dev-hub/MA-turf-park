import { useEffect, useState } from 'react'
import { useNavigate, useLocation, Link } from 'react-router-dom'
import {
  User,
  Phone,
  Lock,
  Eye,
  EyeOff,
  LogIn,
  UserPlus,
  ShieldCheck,
  KeyRound,
  Send,
  MessageCircle,
  ArrowLeft,
} from 'lucide-react'
import AuthLayout from '../components/AuthLayout.jsx'
import OtpInput from '../components/OtpInput.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import { useBookings } from '../context/BookingContext.jsx'
import { useToast } from '../context/ToastContext.jsx'
import { ApiError } from '../lib/api.js'

const inputCls = (err) =>
  `w-full rounded-xl border bg-white/70 dark:bg-white/5 px-4 py-3 pl-11 outline-none transition-all
   focus:ring-2 focus:ring-royal-500 placeholder:text-slate-400
   ${err ? 'border-red-400 ring-1 ring-red-300' : 'border-slate-200 dark:border-white/10'}`

function Field({ label, error, icon: Icon, children }) {
  return (
    <div>
      <label className="mb-1.5 block text-sm font-medium">{label}</label>
      <div className="relative">
        {Icon && (
          <Icon className="pointer-events-none absolute left-3.5 top-1/2 h-5 w-5 -translate-y-1/2 text-royal-500" />
        )}
        {children}
      </div>
      {error && <p className="mt-1.5 text-xs text-red-500">{error}</p>}
    </div>
  )
}

function PasswordField({ label, value, onChange, error, placeholder }) {
  const [show, setShow] = useState(false)
  return (
    <Field label={label} error={error} icon={Lock}>
      <input
        type={show ? 'text' : 'password'}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
        className={`${inputCls(error)} pr-11`}
      />
      <button
        type="button"
        onClick={() => setShow((s) => !s)}
        className="absolute right-3.5 top-1/2 -translate-y-1/2 text-slate-400 transition-colors hover:text-royal-500"
        aria-label={show ? 'Hide password' : 'Show password'}
        tabIndex={-1}
      >
        {show ? <EyeOff className="h-5 w-5" /> : <Eye className="h-5 w-5" />}
      </button>
    </Field>
  )
}

const HEADINGS = {
  login: { title: 'Welcome back', subtitle: 'Sign in to manage and book your slots.' },
  register: { title: 'Create your account', subtitle: 'Join MA Turf Park in seconds.' },
  verify: { title: 'Verify your mobile', subtitle: 'Enter the 6-digit code sent on WhatsApp.' },
  forgot: { title: 'Forgot password?', subtitle: 'We\u2019ll send a reset code to your WhatsApp.' },
  reset: { title: 'Set a new password', subtitle: 'Enter the OTP and choose a new password.' },
}

export default function Auth({ initialView = 'login' }) {
  const navigate = useNavigate()
  const location = useLocation()
  const { isAuthenticated, login, register, verifyOtp, resendOtp, forgotPassword, resetPassword } =
    useAuth()
  const { login: adminLogin } = useBookings()
  const toast = useToast()

  const from = location.state?.from || '/'

  const [view, setView] = useState(initialView)
  const [form, setForm] = useState({ fullName: '', mobile: '', password: '', newPassword: '' })
  const [flowMobile, setFlowMobile] = useState(location.state?.mobile || '')
  const [otp, setOtp] = useState('')
  const [errors, setErrors] = useState({})
  const [loading, setLoading] = useState(false)
  const [cooldown, setCooldown] = useState(0)

  // Already signed in → skip auth entirely and honour the requested destination.
  useEffect(() => {
    if (isAuthenticated && (view === 'login' || view === 'register')) {
      navigate(from === '/' ? '/profile' : from, { replace: true })
    }
  }, [isAuthenticated, view, from, navigate])

  // OTP-carrying views need a mobile in flow state; otherwise fall back.
  useEffect(() => {
    if ((view === 'verify' || view === 'reset') && !flowMobile) {
      setView(view === 'verify' ? 'register' : 'forgot')
    }
  }, [view, flowMobile])

  // Resend cool-down countdown.
  useEffect(() => {
    if (cooldown <= 0) return undefined
    const id = setInterval(() => setCooldown((c) => (c > 0 ? c - 1 : 0)), 1000)
    return () => clearInterval(id)
  }, [cooldown])

  const update = (k, v) => {
    setForm((f) => ({ ...f, [k]: v }))
    setErrors((e) => ({ ...e, [k]: undefined }))
  }
  const setMobile = (v) => update('mobile', v.replace(/\D/g, '').slice(0, 10))
  const validMobile = (m) => /^[6-9]\d{9}$/.test(m.trim())

  const switchMode = (next) => {
    setErrors({})
    setView(next)
  }

  const errorMessage = (err, fallback) =>
    err instanceof ApiError ? err.message : fallback

  // ---- Handlers -----------------------------------------------------------
  const handleLogin = async (ev) => {
    ev.preventDefault()
    const e = {}
    if (!validMobile(form.mobile)) e.mobile = 'Enter a valid 10-digit mobile number.'
    if (!form.password) e.password = 'Password is required.'
    setErrors(e)
    if (Object.keys(e).length) return

    setLoading(true)
    try {
      await login(form.mobile.trim(), form.password)
      toast.success('Welcome back!')
      navigate(from === '/' ? '/' : from, { replace: true })
    } catch (err) {
      if (err instanceof ApiError && err.code === 'MOBILE_NOT_VERIFIED') {
        toast.info('Please verify your mobile number to continue.')
        setFlowMobile(form.mobile.trim())
        setOtp('')
        setCooldown(60)
        try {
          await resendOtp(form.mobile.trim(), 'REGISTRATION')
        } catch {
          /* cool-down active — the verify screen can resend later */
        }
        switchMode('verify')
        return
      }
      // Not a customer — the same mobile + password may be an ADMIN account.
      // Fall back to the admin login and route to the control center.
      try {
        await adminLogin(form.mobile.trim(), form.password)
        toast.success('Welcome, admin!')
        navigate('/admin/dashboard', { replace: true })
        return
      } catch {
        /* not an admin either — surface the original customer error below */
      }
      toast.error(errorMessage(err, 'Login failed. Please try again.'))
    } finally {
      setLoading(false)
    }
  }

  const handleRegister = async (ev) => {
    ev.preventDefault()
    const e = {}
    if (form.fullName.trim().length < 3) e.fullName = 'Enter your full name (min 3 characters).'
    if (!validMobile(form.mobile)) e.mobile = 'Enter a valid 10-digit mobile number.'
    if (form.password.length < 8) e.password = 'Password must be at least 8 characters.'
    setErrors(e)
    if (Object.keys(e).length) return

    setLoading(true)
    try {
      const challenge = await register({
        fullName: form.fullName.trim(),
        mobile: form.mobile.trim(),
        password: form.password,
      })
      setFlowMobile(form.mobile.trim())
      setOtp('')
      setCooldown(challenge?.resendAvailableInSeconds ?? 60)
      toast.success('OTP sent to your WhatsApp number.')
      switchMode('verify')
    } catch (err) {
      toast.error(errorMessage(err, 'Registration failed. Please try again.'))
    } finally {
      setLoading(false)
    }
  }

  const handleVerify = async (ev) => {
    ev.preventDefault()
    if (otp.length !== 6) {
      setErrors({ otp: 'Enter the 6-digit code.' })
      return
    }
    setLoading(true)
    try {
      await verifyOtp(flowMobile, otp)
      toast.success('Mobile verified \u2014 you\u2019re all set!')
      navigate(from === '/' ? '/' : from, { replace: true })
    } catch (err) {
      toast.error(errorMessage(err, 'Verification failed. Please try again.'))
    } finally {
      setLoading(false)
    }
  }

  const handleForgot = async (ev) => {
    ev.preventDefault()
    if (!validMobile(form.mobile)) {
      setErrors({ mobile: 'Enter a valid 10-digit mobile number.' })
      return
    }
    setLoading(true)
    try {
      const res = await forgotPassword(form.mobile.trim())
      setFlowMobile(form.mobile.trim())
      setOtp('')
      setCooldown(res?.resendAvailableInSeconds ?? 60)
      toast.success('If the number is registered, an OTP has been sent on WhatsApp.')
      switchMode('reset')
    } catch (err) {
      toast.error(errorMessage(err, 'Could not send OTP. Please try again.'))
    } finally {
      setLoading(false)
    }
  }

  const handleReset = async (ev) => {
    ev.preventDefault()
    const e = {}
    if (otp.length !== 6) e.otp = 'Enter the 6-digit code.'
    if (form.newPassword.length < 8) e.newPassword = 'Password must be at least 8 characters.'
    setErrors(e)
    if (Object.keys(e).length) return

    setLoading(true)
    try {
      await resetPassword({ mobile: flowMobile, otp, newPassword: form.newPassword })
      toast.success('Password reset! Please sign in.')
      setForm((f) => ({ ...f, password: '', newPassword: '' }))
      setOtp('')
      switchMode('login')
    } catch (err) {
      toast.error(errorMessage(err, 'Could not reset password. Please try again.'))
    } finally {
      setLoading(false)
    }
  }

  const handleResend = async (purpose) => {
    try {
      const res = await resendOtp(flowMobile, purpose)
      setCooldown(res?.resendAvailableInSeconds ?? 60)
      setOtp('')
      toast.success('A new OTP has been sent to your WhatsApp.')
    } catch (err) {
      toast.error(errorMessage(err, 'Could not resend OTP.'))
    }
  }

  // ---- Small building blocks ---------------------------------------------
  const heading = HEADINGS[view]

  const Toggle = (
    <div className="mb-7 grid grid-cols-2 gap-1 rounded-full bg-slate-100 p-1 dark:bg-white/5">
      {[
        { id: 'login', label: 'Sign In' },
        { id: 'register', label: 'Register' },
      ].map((t) => (
        <button
          key={t.id}
          type="button"
          onClick={() => switchMode(t.id)}
          className={`rounded-full py-2.5 text-sm font-semibold transition-all ${
            view === t.id
              ? 'bg-gradient-to-r from-royal-600 to-sky-accent text-white shadow-neon'
              : 'text-slate-500 hover:text-royal-600 dark:text-slate-300 dark:hover:text-sky-accent'
          }`}
        >
          {t.label}
        </button>
      ))}
    </div>
  )

  const ResendRow = ({ purpose }) => (
    <div className="text-center text-sm text-slate-500 dark:text-slate-400">
      {cooldown > 0 ? (
        <span>Resend available in {cooldown}s</span>
      ) : (
        <button
          type="button"
          onClick={() => handleResend(purpose)}
          className="inline-flex items-center gap-1.5 font-semibold text-royal-600 hover:underline dark:text-sky-accent"
        >
          <MessageCircle className="h-4 w-4" /> Resend OTP
        </button>
      )}
    </div>
  )

  const BackLink = ({ to, label }) => (
    <button
      type="button"
      onClick={() => switchMode(to)}
      className="inline-flex items-center gap-1.5 text-sm font-semibold text-royal-600 hover:underline dark:text-sky-accent"
    >
      <ArrowLeft className="h-4 w-4" /> {label}
    </button>
  )

  return (
    <AuthLayout>
      <div className="glass-strong rounded-3xl p-8 sm:p-10">
        {(view === 'login' || view === 'register') && Toggle}

        <div className="mb-7 text-center">
          <h1 className="font-display text-3xl font-extrabold">{heading.title}</h1>
          <p className="mt-2 text-sm text-slate-500 dark:text-slate-400">
            {view === 'verify' || view === 'reset'
              ? `${heading.subtitle} ${flowMobile ? `Sent to ${flowMobile}.` : ''}`
              : heading.subtitle}
          </p>
        </div>

        {/* key on view → smooth fade-up transition between forms */}
        <div key={view} className="animate-fadeUp">
          {view === 'login' && (
            <form onSubmit={handleLogin} className="space-y-5" noValidate>
              <Field label="Mobile Number" error={errors.mobile} icon={Phone}>
                <input
                  type="tel"
                  inputMode="numeric"
                  maxLength={10}
                  value={form.mobile}
                  onChange={(e) => setMobile(e.target.value)}
                  placeholder="10-digit mobile number"
                  className={inputCls(errors.mobile)}
                />
              </Field>
              <PasswordField
                label="Password"
                value={form.password}
                onChange={(v) => update('password', v)}
                error={errors.password}
                placeholder="Your password"
              />
              <div className="flex justify-end">
                <button
                  type="button"
                  onClick={() => switchMode('forgot')}
                  className="text-sm font-semibold text-royal-600 hover:underline dark:text-sky-accent"
                >
                  Forgot password?
                </button>
              </div>
              <button type="submit" disabled={loading} className="btn-neon w-full disabled:opacity-60">
                <LogIn className="h-5 w-5" /> {loading ? 'Signing in\u2026' : 'Sign In'}
              </button>
            </form>
          )}

          {view === 'register' && (
            <form onSubmit={handleRegister} className="space-y-5" noValidate>
              <Field label="Full Name" error={errors.fullName} icon={User}>
                <input
                  type="text"
                  value={form.fullName}
                  onChange={(e) => update('fullName', e.target.value)}
                  placeholder="Your full name"
                  className={inputCls(errors.fullName)}
                />
              </Field>
              <Field label="Mobile Number (WhatsApp)" error={errors.mobile} icon={Phone}>
                <input
                  type="tel"
                  inputMode="numeric"
                  maxLength={10}
                  value={form.mobile}
                  onChange={(e) => setMobile(e.target.value)}
                  placeholder="10-digit WhatsApp number"
                  className={inputCls(errors.mobile)}
                />
              </Field>
              <PasswordField
                label="Password"
                value={form.password}
                onChange={(v) => update('password', v)}
                error={errors.password}
                placeholder="At least 8 characters"
              />
              <button type="submit" disabled={loading} className="btn-neon w-full disabled:opacity-60">
                <UserPlus className="h-5 w-5" /> {loading ? 'Creating account\u2026' : 'Create Account'}
              </button>
              <p className="text-center text-xs text-slate-400">
                We&rsquo;ll send a one-time code to your WhatsApp to verify your number.
              </p>
            </form>
          )}

          {view === 'verify' && (
            <form onSubmit={handleVerify} className="space-y-6" noValidate>
              <div>
                <OtpInput value={otp} onChange={setOtp} />
                {errors.otp && (
                  <p className="mt-2 text-center text-xs text-red-500">{errors.otp}</p>
                )}
              </div>
              <button type="submit" disabled={loading} className="btn-neon w-full disabled:opacity-60">
                <ShieldCheck className="h-5 w-5" /> {loading ? 'Verifying\u2026' : 'Verify & Continue'}
              </button>
              <ResendRow purpose="REGISTRATION" />
              <div className="text-center">
                <BackLink to="register" label="Use a different number" />
              </div>
            </form>
          )}

          {view === 'forgot' && (
            <form onSubmit={handleForgot} className="space-y-5" noValidate>
              <Field label="Mobile Number" error={errors.mobile} icon={Phone}>
                <input
                  type="tel"
                  inputMode="numeric"
                  maxLength={10}
                  value={form.mobile}
                  onChange={(e) => setMobile(e.target.value)}
                  placeholder="Registered 10-digit number"
                  className={inputCls(errors.mobile)}
                />
              </Field>
              <button type="submit" disabled={loading} className="btn-neon w-full disabled:opacity-60">
                <Send className="h-5 w-5" /> {loading ? 'Sending\u2026' : 'Send OTP'}
              </button>
              <div className="text-center">
                <BackLink to="login" label="Back to sign in" />
              </div>
            </form>
          )}

          {view === 'reset' && (
            <form onSubmit={handleReset} className="space-y-5" noValidate>
              <div>
                <label className="mb-2 block text-center text-sm font-medium">Enter OTP</label>
                <OtpInput value={otp} onChange={setOtp} />
                {errors.otp && (
                  <p className="mt-2 text-center text-xs text-red-500">{errors.otp}</p>
                )}
              </div>
              <PasswordField
                label="New Password"
                value={form.newPassword}
                onChange={(v) => update('newPassword', v)}
                error={errors.newPassword}
                placeholder="At least 8 characters"
              />
              <button type="submit" disabled={loading} className="btn-neon w-full disabled:opacity-60">
                <KeyRound className="h-5 w-5" /> {loading ? 'Resetting\u2026' : 'Reset Password'}
              </button>
              <ResendRow purpose="PASSWORD_RESET" />
              <div className="text-center">
                <BackLink to="login" label="Back to sign in" />
              </div>
            </form>
          )}
        </div>
      </div>

      {(view === 'login' || view === 'register') && (
        <p className="mt-6 text-center text-sm text-slate-500 dark:text-slate-400">
          {view === 'login' ? (
            <>
              New to MA Turf?{' '}
              <button
                type="button"
                onClick={() => switchMode('register')}
                className="font-semibold text-royal-600 hover:underline dark:text-sky-accent"
              >
                Create an account
              </button>
            </>
          ) : (
            <>
              Already have an account?{' '}
              <button
                type="button"
                onClick={() => switchMode('login')}
                className="font-semibold text-royal-600 hover:underline dark:text-sky-accent"
              >
                Sign in
              </button>
            </>
          )}
        </p>
      )}

      <p className="mt-4 text-center text-xs text-slate-400">
        <Link to="/" className="hover:text-royal-600 dark:hover:text-sky-accent">
          &larr; Back to home
        </Link>
      </p>
    </AuthLayout>
  )
}
