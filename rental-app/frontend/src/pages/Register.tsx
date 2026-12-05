import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Car, Loader2 } from 'lucide-react'
import { useAuth } from '../context/AuthContext'

const PASSWORD_RULE = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&#^()_+\-=]).{8,100}$/
const PHONE_RULE = /^[0-9+\- ]{7,20}$/

export default function Register() {
  const { register } = useAuth()
  const navigate = useNavigate()

  const [form, setForm] = useState({
    fullName: '',
    email: '',
    phone: '',
    password: '',
    confirmPassword: '',
  })
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  const update = (key: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) =>
    setForm((f) => ({ ...f, [key]: e.target.value }))

  const submit = async (e: React.FormEvent) => {
    e.preventDefault()
    setError('')

    if (!PASSWORD_RULE.test(form.password)) {
      setError('Password must be at least 8 characters and include upper case, lower case, a number and a special character.')
      return
    }
    if (form.password !== form.confirmPassword) {
      setError('Passwords do not match.')
      return
    }
    if (!PHONE_RULE.test(form.phone)) {
      setError('Phone number must contain 7 to 20 digits.')
      return
    }

    setSubmitting(true)
    try {
      await register(form)
      navigate('/login', { state: { registered: true }, replace: true })
    } catch (err) {
      setError((err as Error).message || 'Registration failed.')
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
          <h1 className="text-4xl font-extrabold leading-tight">Join Rentaly.</h1>
          <p className="mt-4 max-w-md text-brand-100">
            Create your free account and start booking affordable cars by the hour today.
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

          <h2 className="text-2xl font-extrabold text-slate-900">Create your account</h2>
          <p className="mt-1 text-sm text-slate-500">It only takes a minute.</p>

          <form onSubmit={submit} className="mt-6 space-y-4">
            <div>
              <label className="label" htmlFor="fullName">Full name</label>
              <input id="fullName" required value={form.fullName} onChange={update('fullName')} className="input" placeholder="Your name" />
            </div>
            <div>
              <label className="label" htmlFor="email">Email</label>
              <input id="email" type="email" required value={form.email} onChange={update('email')} className="input" placeholder="you@example.com" autoComplete="email" />
            </div>
            <div>
              <label className="label" htmlFor="phone">Phone</label>
              <input id="phone" required value={form.phone} onChange={update('phone')} className="input" placeholder="+91 90000 00000" />
            </div>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <div>
                <label className="label" htmlFor="password">Password</label>
                <input id="password" type="password" required value={form.password} onChange={update('password')} className="input" placeholder="••••••••" autoComplete="new-password" />
              </div>
              <div>
                <label className="label" htmlFor="confirmPassword">Confirm</label>
                <input id="confirmPassword" type="password" required value={form.confirmPassword} onChange={update('confirmPassword')} className="input" placeholder="••••••••" autoComplete="new-password" />
              </div>
            </div>
            <p className="text-xs text-slate-500">
              Use at least 8 characters with upper case, lower case, a number and a special character.
            </p>

            {error && (
              <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 ring-1 ring-red-200">{error}</p>
            )}

            <button type="submit" disabled={submitting} className="btn-primary w-full">
              {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
              Create account
            </button>
          </form>

          <p className="mt-6 text-center text-sm text-slate-600">
            Already have an account?{' '}
            <Link to="/login" className="font-semibold text-brand-700 hover:underline">Sign in</Link>
          </p>
        </div>
      </div>
    </div>
  )
}
