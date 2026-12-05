import { Link } from 'react-router-dom'
import { CalendarCheck, Mail, Phone, ShieldCheck, UserRound } from 'lucide-react'
import { useAuth } from '../context/AuthContext'
import { formatDate } from '../utils/format'

export default function Profile() {
  const { user } = useAuth()

  return (
    <div className="max-w-3xl">
      <h1 className="text-2xl font-extrabold tracking-tight text-slate-900">My profile</h1>
      <p className="text-sm text-slate-500">Your account details.</p>

      <div className="card mt-6 p-6">
        <div className="flex items-center gap-4">
          <span className="flex h-16 w-16 items-center justify-center rounded-2xl bg-brand-600 text-2xl font-bold text-white">
            {user?.fullName?.charAt(0).toUpperCase() ?? 'U'}
          </span>
          <div>
            <p className="text-xl font-bold text-slate-900">{user?.fullName}</p>
            <span className="badge mt-1 bg-brand-50 text-brand-700 ring-1 ring-brand-100">{user?.role}</span>
          </div>
        </div>

        <dl className="mt-8 grid gap-4 sm:grid-cols-2">
          <Field icon={UserRound} label="Full name" value={user?.fullName ?? '—'} />
          <Field icon={Mail} label="Email" value={user?.email ?? '—'} />
          <Field icon={Phone} label="Phone" value={user?.phone ?? '—'} />
          <Field icon={ShieldCheck} label="Role" value={user?.role ?? '—'} />
          <Field icon={CalendarCheck} label="Member since" value={formatDate(user?.createdAt)} />
        </dl>

        <div className="mt-8 flex gap-3">
          <Link to="/user/bookings" className="btn-primary">My bookings</Link>
          <Link to="/cars" className="btn-secondary">Browse cars</Link>
        </div>
      </div>

      <p className="mt-4 text-xs text-slate-400">
        Profile details are managed by the platform. Contact support to update your information.
      </p>
    </div>
  )
}

function Field({ icon: Icon, label, value }: { icon: typeof Mail; label: string; value: string }) {
  return (
    <div className="rounded-xl bg-slate-50 p-4">
      <dt className="flex items-center gap-2 text-xs font-medium uppercase tracking-wide text-slate-500">
        <Icon className="h-4 w-4 text-slate-400" /> {label}
      </dt>
      <dd className="mt-1 font-semibold text-slate-900">{value}</dd>
    </div>
  )
}
