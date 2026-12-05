import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { CalendarCheck, Car, CheckCircle2, Clock, IndianRupee, Plus } from 'lucide-react'
import { apiGet } from '../api/client'
import type { Booking } from '../types'
import { useAuth } from '../context/AuthContext'
import StatCard from '../components/StatCard'
import { formatDateTime, inr, statusClasses } from '../utils/format'

export default function CustomerDashboard() {
  const { user } = useAuth()
  const [bookings, setBookings] = useState<Booking[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    apiGet<Booking[]>('/api/bookings')
      .then((data) => {
        if (active) setBookings(data)
      })
      .catch((err) => {
        if (active) setError(err.message || 'Could not load your bookings.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [])

  const activeCount = bookings.filter((b) => b.bookingStatus === 'PENDING' || b.bookingStatus === 'CONFIRMED').length
  const completed = bookings.filter((b) => b.bookingStatus === 'COMPLETED')
  const spent = completed.reduce((sum, b) => sum + Number(b.totalPrice), 0)
  const upcoming = bookings
    .filter((b) => b.bookingStatus === 'PENDING' || b.bookingStatus === 'CONFIRMED')
    .sort((a, b) => new Date(a.pickupDatetime).getTime() - new Date(b.pickupDatetime).getTime())
    .slice(0, 3)

  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-slate-900">
            Hello, {user?.fullName?.split(' ')[0] ?? 'there'} 👋
          </h1>
          <p className="text-sm text-slate-500">Here is a snapshot of your rentals.</p>
        </div>
        <Link to="/cars" className="btn-primary">
          <Plus className="h-4 w-4" /> New booking
        </Link>
      </div>

      {error && (
        <div className="mt-4 rounded-lg bg-red-50 px-4 py-3 text-sm text-red-700 ring-1 ring-red-200">{error}</div>
      )}

      <div className="mt-6 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="Total bookings" value={bookings.length} icon={CalendarCheck} to="/user/bookings" tone="brand" />
        <StatCard label="Active bookings" value={activeCount} icon={Clock} to="/user/bookings" tone="amber" />
        <StatCard label="Completed rides" value={completed.length} icon={CheckCircle2} to="/user/bookings" tone="emerald" />
        <StatCard label="Total spent" value={inr(spent)} icon={IndianRupee} to="/user/bookings" tone="slate" />
      </div>

      <div className="mt-8 grid gap-6 lg:grid-cols-3">
        <div className="card p-5 lg:col-span-2">
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-bold text-slate-900">Upcoming rentals</h2>
            <Link to="/user/bookings" className="text-sm font-semibold text-brand-700 hover:underline">View all</Link>
          </div>

          {loading ? (
            <div className="mt-4 space-y-3">
              {[0, 1].map((i) => <div key={i} className="h-20 animate-pulse rounded-xl bg-slate-100" />)}
            </div>
          ) : upcoming.length > 0 ? (
            <ul className="mt-4 space-y-3">
              {upcoming.map((b) => (
                <li key={b.id} className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 p-4">
                  <div>
                    <p className="font-semibold text-slate-900">{b.carBrand} {b.carName}</p>
                    <p className="text-sm text-slate-500">
                      {formatDateTime(b.pickupDatetime)} → {formatDateTime(b.returnDatetime)}
                    </p>
                  </div>
                  <div className="flex items-center gap-3">
                    <span className={`badge ${statusClasses(b.bookingStatus)}`}>{b.bookingStatus}</span>
                    <span className="font-bold text-slate-900">{inr(b.totalPrice)}</span>
                  </div>
                </li>
              ))}
            </ul>
          ) : (
            <div className="mt-4 rounded-xl border border-dashed border-slate-300 p-8 text-center">
              <Car className="mx-auto h-8 w-8 text-slate-300" />
              <p className="mt-2 text-sm text-slate-500">No upcoming rentals yet.</p>
              <Link to="/cars" className="btn-primary mt-4">Browse cars</Link>
            </div>
          )}
        </div>

        <div className="card p-5">
          <h2 className="text-lg font-bold text-slate-900">Quick actions</h2>
          <div className="mt-4 space-y-2">
            <Link to="/cars" className="flex items-center justify-between rounded-lg bg-slate-50 px-4 py-3 text-sm font-medium text-slate-700 transition hover:bg-brand-50 hover:text-brand-700">
              Browse the fleet <Car className="h-4 w-4" />
            </Link>
            <Link to="/user/bookings" className="flex items-center justify-between rounded-lg bg-slate-50 px-4 py-3 text-sm font-medium text-slate-700 transition hover:bg-brand-50 hover:text-brand-700">
              Manage bookings <CalendarCheck className="h-4 w-4" />
            </Link>
            <Link to="/user/profile" className="flex items-center justify-between rounded-lg bg-slate-50 px-4 py-3 text-sm font-medium text-slate-700 transition hover:bg-brand-50 hover:text-brand-700">
              My profile <CheckCircle2 className="h-4 w-4" />
            </Link>
          </div>
        </div>
      </div>
    </div>
  )
}
