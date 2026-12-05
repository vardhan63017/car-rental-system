import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { CalendarCheck, Car, Loader2, XCircle } from 'lucide-react'
import { apiGet, apiPost } from '../api/client'
import type { Booking, BookingStatus } from '../types'
import { formatDateTime, inr, statusClasses } from '../utils/format'

const FILTERS: { label: string; value: 'ALL' | BookingStatus }[] = [
  { label: 'All', value: 'ALL' },
  { label: 'Pending', value: 'PENDING' },
  { label: 'Confirmed', value: 'CONFIRMED' },
  { label: 'Completed', value: 'COMPLETED' },
  { label: 'Cancelled', value: 'CANCELLED' },
]

export default function CustomerBookings() {
  const [bookings, setBookings] = useState<Booking[]>([])
  const [loading, setLoading] = useState(true)
  const [filter, setFilter] = useState<'ALL' | BookingStatus>('ALL')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [cancellingId, setCancellingId] = useState<number | null>(null)

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const data = await apiGet<Booking[]>('/api/bookings')
      setBookings(data)
    } catch (err) {
      setError((err as Error).message || 'Could not load bookings.')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const cancel = async (id: number) => {
    if (!window.confirm('Cancel this booking? The time slot will be released.')) return
    setCancellingId(id)
    setError('')
    setNotice('')
    try {
      await apiPost(`/api/bookings/${id}/cancel`)
      setNotice('Booking cancelled.')
      await load()
    } catch (err) {
      setError((err as Error).message || 'Could not cancel the booking.')
    } finally {
      setCancellingId(null)
    }
  }

  const visible = filter === 'ALL' ? bookings : bookings.filter((b) => b.bookingStatus === filter)

  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-slate-900">My bookings</h1>
          <p className="text-sm text-slate-500">Track and manage all your rentals.</p>
        </div>
        <Link to="/cars" className="btn-primary">
          <Car className="h-4 w-4" /> Book a car
        </Link>
      </div>

      <div className="mt-5 flex flex-wrap gap-2">
        {FILTERS.map((f) => (
          <button
            key={f.value}
            onClick={() => setFilter(f.value)}
            className={`rounded-full px-4 py-1.5 text-sm font-medium transition ${
              filter === f.value
                ? 'bg-brand-600 text-white'
                : 'bg-white text-slate-600 ring-1 ring-slate-200 hover:bg-slate-50'
            }`}
          >
            {f.label}
          </button>
        ))}
      </div>

      {error && <div className="mt-4 rounded-lg bg-red-50 px-4 py-3 text-sm text-red-700 ring-1 ring-red-200">{error}</div>}
      {notice && <div className="mt-4 rounded-lg bg-emerald-50 px-4 py-3 text-sm text-emerald-700 ring-1 ring-emerald-200">{notice}</div>}

      {loading ? (
        <div className="mt-6 space-y-3">
          {[0, 1, 2].map((i) => <div key={i} className="h-24 animate-pulse rounded-xl bg-slate-100" />)}
        </div>
      ) : visible.length === 0 ? (
        <div className="mt-8 rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center">
          <CalendarCheck className="mx-auto h-10 w-10 text-slate-300" />
          <p className="mt-3 text-lg font-semibold text-slate-800">No bookings here</p>
          <p className="mt-1 text-sm text-slate-500">
            {bookings.length === 0 ? 'You have not booked a car yet.' : 'No bookings match this filter.'}
          </p>
          <Link to="/cars" className="btn-primary mt-5">Browse cars</Link>
        </div>
      ) : (
        <div className="mt-6 space-y-3">
          {visible.map((b) => {
            const cancellable = b.bookingStatus === 'PENDING' || b.bookingStatus === 'CONFIRMED'
            return (
              <div key={b.id} className="card flex flex-wrap items-center justify-between gap-4 p-5">
                <div className="min-w-0">
                  <div className="flex flex-wrap items-center gap-2">
                    <p className="font-bold text-slate-900">{b.carBrand} {b.carName}</p>
                    <span className={`badge ${statusClasses(b.bookingStatus)}`}>{b.bookingStatus}</span>
                    <span className="text-xs text-slate-400">#{b.id}</span>
                  </div>
                  <p className="mt-1 text-sm text-slate-600">
                    {formatDateTime(b.pickupDatetime)} → {formatDateTime(b.returnDatetime)}
                  </p>
                  <p className="mt-0.5 text-xs text-slate-500">
                    {b.billableHours} billable hour{b.billableHours === 1 ? '' : 's'} · {inr(b.pricePerHourSnapshot)}/hr
                  </p>
                </div>

                <div className="flex items-center gap-4">
                  <div className="text-right">
                    <p className="text-xs text-slate-500">Total</p>
                    <p className="text-lg font-bold text-slate-900">{inr(b.totalPrice)}</p>
                  </div>
                  {cancellable && (
                    <button
                      onClick={() => cancel(b.id)}
                      disabled={cancellingId === b.id}
                      className="btn-danger"
                    >
                      {cancellingId === b.id ? <Loader2 className="h-4 w-4 animate-spin" /> : <XCircle className="h-4 w-4" />}
                      Cancel
                    </button>
                  )}
                  <Link to={`/cars/${b.carId}`} className="btn-secondary">View car</Link>
                </div>
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}
