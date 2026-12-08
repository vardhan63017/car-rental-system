import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Car, Loader2, AlertCircle } from 'lucide-react'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'
import { apiPostJson } from '../api/client'

const PASSWORD_RULE = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&#^()_+\-=]).{8,100}$/
const PHONE_RULE = /^[0-9+\- ]{7,20}$/
const DL_RULE = /\.(pdf|jpg|jpeg|png)$/i

export default function Register() {
  const { register } = useAuth()
  const { toast } = useToast()
  const navigate = useNavigate()

  const [form, setForm] = useState({
    fullName: '',
    email: '',
    phone: '',
    password: '',
    confirmPassword: '',
  })
  const [dlFile, setDlFile] = useState<File | null>(null)
  const [dlPreview, setDlPreview] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [otp, setOtp] = useState('')
  const [otpSent, setOtpSent] = useState(false)
  const [emailVerified, setEmailVerified] = useState(false)
  const [sendingOtp, setSendingOtp] = useState(false)
  const [verifyingOtp, setVerifyingOtp] = useState(false)
  const [verificationMessage, setVerificationMessage] = useState('')

  const update = (key: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) => {
    setForm((f) => ({ ...f, [key]: e.target.value }))
    if (key === 'email') {
      setEmailVerified(false)
      setOtpSent(false)
      setOtp('')
      setVerificationMessage('')
      setError('')
    }
  }

  const sendOtp = async () => {
    const emailInput = document.getElementById('email') as HTMLInputElement
    if (!emailInput.checkValidity()) {
      emailInput.reportValidity()
      return
    }

    setError('')
    setVerificationMessage('')
    setOtpSent(false)
    setOtp('')
    setEmailVerified(false)
    setSendingOtp(true)
    try {
      const response = await apiPostJson<{ message: string }>('/api/auth/email-verification/send', {
        email: form.email.trim(),
      })
      setOtpSent(true)
      setVerificationMessage(response.message)
    } catch (err) {
      setError((err as Error).message || 'Could not send the verification code.')
    } finally {
      setSendingOtp(false)
    }
  }

  const verifyOtp = async () => {
    if (!/^\d{6}$/.test(otp)) {
      setError('Enter the 6-digit verification code.')
      return
    }

    setError('')
    setVerificationMessage('')
    setVerifyingOtp(true)
    try {
      const response = await apiPostJson<{ message: string }>('/api/auth/email-verification/verify', {
        email: form.email.trim(),
        code: otp,
      })
      setEmailVerified(true)
      setVerificationMessage(response.message)
    } catch (err) {
      setError((err as Error).message || 'Email verification failed.')
    } finally {
      setVerifyingOtp(false)
    }
  }

  const handleDlChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0]
    if (file) {
      if (!DL_RULE.test(file.name)) {
        setError('Driving license must be a PDF, JPG, or PNG file.')
        e.target.value = ''
        return
      }
      if (file.size > 5 * 1024 * 1024) {
        setError('Driving license file must be less than 5MB.')
        e.target.value = ''
        return
      }
      setDlFile(file)
      setDlPreview(URL.createObjectURL(file))
      setError('')
    }
  }

  const clearDl = () => {
    setDlFile(null)
    setDlPreview('')
  }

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
    if (!emailVerified) {
      setError('Verify your email before creating an account.')
      return
    }
    if (!PHONE_RULE.test(form.phone)) {
      setError('Phone number must contain 7 to 20 digits.')
      return
    }
    if (!dlFile) {
      setError('Please upload your driving license.')
      return
    }

    setSubmitting(true)
    try {
      const response = await register(form, dlFile)
      toast(response.message || 'Registration successful. Please log in.', 'success')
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
              <div className="flex gap-2">
                <input id="email" type="email" required value={form.email} onChange={update('email')} disabled={sendingOtp || verifyingOtp} className="input min-w-0 flex-1" placeholder="you@example.com" autoComplete="email" />
                <button
                  type="button"
                  onClick={sendOtp}
                  disabled={sendingOtp || emailVerified}
                  className="btn-secondary shrink-0"
                >
                  {sendingOtp && <Loader2 className="h-4 w-4 animate-spin" />}
                  {emailVerified ? 'Verified' : otpSent ? 'Resend code' : 'Verify Email'}
                </button>
              </div>
              {otpSent && !emailVerified && (
                <div className="mt-3 flex gap-2">
                  <input
                    type="text"
                    inputMode="numeric"
                    autoComplete="one-time-code"
                    maxLength={6}
                    value={otp}
                    onChange={(e) => setOtp(e.target.value.replace(/\D/g, ''))}
                    className="input min-w-0 flex-1"
                    placeholder="6-digit code"
                    aria-label="Email verification code"
                  />
                  <button
                    type="button"
                    onClick={verifyOtp}
                    disabled={verifyingOtp}
                    className="btn-secondary shrink-0"
                  >
                    {verifyingOtp && <Loader2 className="h-4 w-4 animate-spin" />}
                    Confirm
                  </button>
                </div>
              )}
              {verificationMessage && (
                <p className={`mt-2 text-xs ${emailVerified ? 'text-green-700' : 'text-slate-500'}`}>
                  {verificationMessage}
                </p>
              )}
              {!emailVerified && (
                <p className="mt-2 text-xs text-slate-500">
                  A valid email domain does not confirm that this inbox exists. Registration is blocked until you enter the code.
                </p>
              )}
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
            <div>
              <label className="label" htmlFor="drivingLicense">Driving License</label>
              <div className="relative">
                <input
                  type="file"
                  id="drivingLicense"
                  accept=".pdf,.jpg,.jpeg,.png"
                  onChange={handleDlChange}
                  className="input file:mr-4 file:py-2 file:px-4 file:rounded-full file:border-0 file:text-sm file:font-semibold file:text-slate-600 file:bg-slate-100 hover:file:bg-slate-200"
                />
                {dlPreview && (
                  <button
                    type="button"
                    onClick={clearDl}
                    className="absolute inset-y-0 right-0 flex items-center pr-2"
                  >
                    <AlertCircle className="h-4 w-4 text-slate-400" />
                  </button>
                )}
              </div>
              {dlPreview && (
                <div className="mt-2 flex items-center gap-2 rounded-lg bg-slate-100 p-2">
                  {dlFile?.type.startsWith('image/') ? (
                    <img src={dlPreview} alt="Preview" className="h-10 w-10 rounded object-cover" />
                  ) : (
                    <svg className="h-10 w-10 text-slate-500" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                      <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M4 16v1a2 2 0 002 2h10a2 2 0 002-2V5a2 2 0 00-2-2H6a2 2 0 00-2-2v1M9 7h6m-6 4h6m-6 4h3" />
                    </svg>
                  )}
                  <span className="text-sm text-slate-600">{dlFile?.name}</span>
                </div>
              )}
              <p className="text-xs text-slate-500">
                Upload a clear photo or PDF of your driving license (max 5MB, PDF/JPG/PNG).
              </p>
            </div>
            <p className="text-xs text-slate-500">
              Use at least 8 characters with upper case, lower case, a number and a special character.
            </p>

            {error && (
              <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 ring-1 ring-red-200">
                {error}
                {error === 'Account already exists. Please login.' && (
                  <> <Link to="/login" className="font-semibold underline">Login</Link></>
                )}
              </p>
            )}

            <button type="submit" disabled={submitting} className="btn-primary w-full">
              {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
              Create account
            </button>
          </form>

          <p className="mt-6 text-center text-sm text-slate-600">
            Your driving license will be reviewed for verification. By registering, you agree to our terms.
          </p>
          <p className="mt-3 text-center text-sm text-slate-600">
            Already have an account?{' '}
            <Link to="/login" className="font-semibold text-brand-700 hover:underline">Sign in</Link>
          </p>
        </div>
      </div>
    </div>
  )
}
