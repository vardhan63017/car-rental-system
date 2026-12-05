import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { Car, CheckCircle2, Loader2, Lock, Mail } from 'lucide-react'
import { useAuth } from '../context/AuthContext'

interface LocationState {
  from?: string
  registered?: boolean
}

export default function Login() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const state = (location.state ?? {}) as LocationState

  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  const submit = async (e: React.FormEvent) => {
    e.preventDefault()
    setError('')
    setSubmitting(true)
    try {
      const user = await login(email.trim(), password)
      const target = state.from || (user.role === 'ADMIN' ? '/admin/dashboard' : '/user/dashboard')
      navigate(target, { replace: true })
    } catch (err) {
      setError((err as Error).message || 'Invalid email or password.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="flex min-h-screen">
      <div className="hidden w-1/2 flex-col justify-between bg-gradient-to-br from-brand-700 to-brand-900 p-12 text-white lg:flex">
        <Link to="/" className="flex items-center gap-2">
          <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-white/15">
            <Car className="h-5 w-5" />
          </span>
          <span className="text-2xl font-extrabold tracking-tight">RENTALY</span>
        </Link>
        <div>
          <h1 className="text-4xl font-extrabold leading-tight">Welcome back.</h1>
          <p className="mt-4 max-w-md text-brand-100">
            Sign in to manage your bookings, browse the fleet and hit the road by the hour.
          </p>
        </div>
        <p className="text-sm text-brand-200">Your Journey, Your Car, Your Way.</p>
      </div>

      <div className="flex w-full items-center justify-center bg-slate-50 p-6 lg:w-1/2">
        <div className="w-full max-w-md">
          <Link to="/" className="mb-8 flex items-center gap-2 lg:hidden">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-brand-600 text-white">
              <Car className="h-5 w-5" />
            </span>
            <span className="text-xl font-extrabold tracking-tight text-slate-900">RENTALY</span>
          </Link>

          <h2 className="text-2xl font-extrabold text-slate-900">Sign in</h2>
          <p className="mt-1 text-sm text-slate-500">Enter your details to access your account.</p>

          {state.registered && (
            <div className="mt-4 flex items-start gap-2 rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700 ring-1 ring-emerald-200">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
              Registration successful. Please sign in.
            </div>
          )}

          <form onSubmit={submit} className="mt-6 space-y-4">
            <div>
              <label className="label" htmlFor="email">Email</label>
              <div className="relative">
                <Mail className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
                <input
                  id="email"
                  type="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="you@example.com"
                  className="input pl-9"
                  autoComplete="email"
                />
              </div>
            </div>

            <div>
              <label className="label" htmlFor="password">Password</label>
              <div className="relative">
                <Lock className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
                <input
                  id="password"
                  type="password"
                  required
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="••••••••"
                  className="input pl-9"
                  autoComplete="current-password"
                />
              </div>
            </div>

            {error && (
              <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 ring-1 ring-red-200">{error}</p>
            )}

            <button type="submit" disabled={submitting} className="btn-primary w-full">
              {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
              Sign in
            </button>
          </form>

          <p className="mt-6 text-center text-sm text-slate-600">
            New to Rentaly?{' '}
            <Link to="/register" className="font-semibold text-brand-700 hover:underline">Create an account</Link>
          </p>

          <div className="mt-8 rounded-lg bg-slate-100 px-4 py-3 text-xs text-slate-500">
            <p className="font-semibold text-slate-600">Demo admin</p>
            <p>admin@rentaly.com · Admin@123</p>
          </div>
        </div>
      </div>
    </div>
  )
}
