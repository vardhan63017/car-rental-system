import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { Car, CheckCircle2, Loader2, Mail, ShieldCheck } from 'lucide-react'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'

interface LocationState {
  email?: string
}

export default function VerifyOtp() {
  const { verifyOtp, resendOtp, refresh } = useAuth()
  const { toast } = useToast()
  const navigate = useNavigate()
  const location = useLocation()
  const state = (location.state ?? {}) as LocationState

  const [email, setEmail] = useState(state.email ?? '')
  const [otp, setOtp] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [resending, setResending] = useState(false)
  const [cooldown, setCooldown] = useState(state.email ? 60 : 0)
  const inputRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    inputRef.current?.focus()
  }, [])

  useEffect(() => {
    if (cooldown <= 0) return
    const timer = window.setInterval(() => {
      setCooldown((value) => (value > 0 ? value - 1 : 0))
    }, 1000)
    return () => window.clearInterval(timer)
  }, [cooldown])

  const submit = async (e: React.FormEvent) => {
    e.preventDefault()
    setError('')

    const cleanEmail = email.trim().toLowerCase()
    if (!cleanEmail) {
      setError('Please enter the email address you registered with.')
      return
    }
    if (!/^\d{6}$/.test(otp)) {
      setError('Please enter the 6-digit code from your email.')
      return
    }

    setSubmitting(true)
    try {
      const res = await verifyOtp(cleanEmail, otp)
      await refresh()
      toast('Email verified. Your account has been created.', 'success')
      navigate(res.user?.role === 'ADMIN' ? '/admin/dashboard' : '/user/dashboard', {
        replace: true,
      })
    } catch (err) {
      setError((err as Error).message || 'Verification failed. Please try again.')
    } finally {
      setSubmitting(false)
    }
  }

  const resend = async () => {
    if (cooldown > 0 || resending) return
    setError('')

    const cleanEmail = email.trim().toLowerCase()
    if (!cleanEmail) {
      setError('Please enter the email address you registered with.')
      return
    }

    setResending(true)
    try {
      const res = await resendOtp(cleanEmail)
      toast(res.message || 'A new verification code has been sent.', 'success')
      setCooldown(60)
    } catch (err) {
      setError((err as Error).message || 'Could not resend the verification code.')
    } finally {
      setResending(false)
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
          <h1 className="text-4xl font-extrabold leading-tight">Check your inbox.</h1>
          <p className="mt-4 max-w-md text-brand-100">
            We sent a one-time code to your email. Enter it to verify your address and finish
            creating your Rentaly account.
          </p>
        </div>
        <p className="text-sm text-brand-200">Your Journey, Your Car, Your Way.</p>
      </div>

      <div className="flex w-full items-center justify-center bg-slate-50 p-6 lg:w-1/2">
        <div className="w-full max-w-md py-8">
          <Link to="/" className="mb-6 flex items-center gap-2 lg:hidden">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-brand-600 text-white">
              <Car className="h-5 w-5" />
            </span>
            <span className="text-xl font-extrabold tracking-tight text-slate-900">RENTALY</span>
          </Link>

          <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-xl bg-brand-50 text-brand-700">
            <ShieldCheck className="h-6 w-6" />
          </div>
          <h2 className="text-2xl font-extrabold text-slate-900">Verify your email</h2>
          <p className="mt-1 text-sm text-slate-500">
            Enter the 6-digit code we sent to{' '}
            <span className="font-semibold text-slate-700">{email || 'your email'}</span>.
          </p>

          <form onSubmit={submit} className="mt-6 space-y-4">
            <div>
              <label className="label" htmlFor="email">
                Email
              </label>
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
              <label className="label" htmlFor="otp">
                Verification code
              </label>
              <input
                id="otp"
                ref={inputRef}
                inputMode="numeric"
                pattern="[0-9]*"
                maxLength={6}
                value={otp}
                onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
                placeholder="123456"
                className="input text-center text-2xl font-bold tracking-[0.5em]"
                autoComplete="one-time-code"
              />
              <p className="mt-1.5 text-xs text-slate-500">
                The code expires in 10 minutes. Check your spam folder if you cannot find it.
              </p>
            </div>

            {error && (
              <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 ring-1 ring-red-200">
                {error}
              </p>
            )}

            <button type="submit" disabled={submitting} className="btn-primary w-full">
              {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
              Verify email
            </button>
          </form>

          <div className="mt-4 flex items-center justify-between text-sm">
            <span className="text-slate-500">
              {cooldown > 0 ? `Resend available in ${cooldown}s` : 'Did not get the code?'}
            </span>
            <button
              type="button"
              onClick={resend}
              disabled={cooldown > 0 || resending}
              className="inline-flex items-center gap-1 font-semibold text-brand-700 hover:underline disabled:cursor-not-allowed disabled:text-slate-400 disabled:no-underline"
            >
              {resending && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
              Resend code
            </button>
          </div>

          <div className="mt-6 flex items-start gap-2 rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700 ring-1 ring-emerald-200">
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
            Your account is created only after this step is verified.
          </div>

          <p className="mt-6 text-center text-sm text-slate-600">
            Wrong email?{' '}
            <Link to="/register" className="font-semibold text-brand-700 hover:underline">
              Register again
            </Link>
          </p>
        </div>
      </div>
    </div>
  )
}
