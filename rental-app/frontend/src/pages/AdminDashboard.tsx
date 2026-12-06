import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  CalendarCheck,
  Car,
  CheckCircle2,
  Clock,
  IndianRupee,
  Loader2,
  Users,
  XCircle,
} from 'lucide-react'
import { apiGet, apiPost } from '../api/client'
import type { AdminStats, Booking } from '../types'
import StatCard from '../components/StatCard'
import { formatDateTime, inr, paymentStatusClasses, statusClasses } from '../utils/format'

export default function AdminDashboard() {
  const [stats, setStats] = useState<AdminStats | null>(null)
  const [bookings, setBookings] = useState<Booking[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [actingId, setActingId] = useState<number | null>(null)

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const [s, b] = await Promise.all([
        apiGet<AdminStats>('/api/admin/dashboard'),
        apiGet<Booking[]>('/api/admin/bookings'),
      ])
      setStats(s)
      setBookings(b)
    } catch (err) {
      setError((err as Error).message || 'Could not load dashboard.')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const act = async (id: number, action: 'confirm' | 'reject' | 'complete') => {
    setActingId(id)
    setError('')
    setNotice('')
    try {
      await apiPost(`/api/admin/bookings/${id}/${action}`)
      setNotice(`Booking #${id} ${action === 'complete' ? 'marked completed' : `${action}ed`}.`)
      await load()
    } catch (err) {
      setError((err as Error).message || 'Action failed.')
    } finally {
      setActingId(null)
    }
  }

  const recent = bookings.slice(0, 6)

  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-slate-900">Admin dashboard</h1>
          <p className="text-sm text-slate-500">Overview of your fleet and bookings.</p>
        </div>
        <Link to="/admin/cars" className="btn-primary">
          <Car className="h-4 w-4" /> Manage cars
        </Link>
      </div>

      {error && <div className="mt-4 rounded-lg bg-red-50 px-4 py-3 text-sm text-red-700 ring-1 ring-red-200">{error}</div>}
      {notice && <div className="mt-4 rounded-lg bg-emerald-50 px-4 py-3 text-sm text-emerald-700 ring-1 ring-emerald-200">{notice}</div>}

      {loading || !stats ? (
        <div className="mt-6 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {[0, 1, 2, 3, 4, 5, 6, 7].map((i) => <div key={i} className="card h-24 animate-pulse bg-slate-100" />)}
        </div>
      ) : (
        <>
          <div className="mt-6 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <StatCard label="Total cars" value={stats.totalCars} icon={Car} to="/admin/cars" tone="brand" />
            <StatCard label="Available cars" value={stats.availableCars} icon={CheckCircle2} to="/admin/cars" tone="emerald" />
            <StatCard label="Customers" value={stats.totalCustomers} icon={Users} to="/admin/customers" tone="slate" />
            <StatCard label="Total bookings" value={stats.totalBookings} icon={CalendarCheck} to="/admin/bookings" tone="brand" />
            <StatCard label="Pending" value={stats.pendingBookings} icon={Clock} to="/admin/bookings" tone="amber" />
            <StatCard label="Confirmed" value={stats.confirmedBookings} icon={CheckCircle2} to="/admin/bookings" tone="brand" />
            <StatCard label="Completed" value={stats.completedBookings} icon={CheckCircle2} to="/admin/bookings" tone="emerald" />
            <StatCard label="Cancelled" value={stats.cancelledBookings} icon={XCircle} to="/admin/bookings" tone="red" />
          </div>

          <div className="mt-4 rounded-2xl bg-slate-900 p-6 text-white">
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div className="flex items-center gap-4">
                <span className="flex h-12 w-12 items-center justify-center rounded-xl bg-white/10">
                  <IndianRupee className="h-6 w-6" />
                </span>
                <div>
                  <p className="text-sm text-slate-300">Revenue from completed bookings</p>
                  <p className="text-3xl font-extrabold">{inr(stats.revenue)}</p>
                </div>
              </div>
              <Link to="/admin/bookings" className="btn bg-white text-slate-900 hover:bg-slate-100">
                Review bookings
              </Link>
            </div>
          </div>
        </>
      )}

      <div className="card mt-8 overflow-hidden">
        <div className="flex items-center justify-between border-b border-slate-100 p-5">
          <h2 className="text-lg font-bold text-slate-900">Recent bookings</h2>
          <Link to="/admin/bookings" className="text-sm font-semibold text-brand-700 hover:underline">View all</Link>
        </div>

        {loading ? (
          <div className="space-y-2 p-5">
            {[0, 1, 2].map((i) => <div key={i} className="h-12 animate-pulse rounded-lg bg-slate-100" />)}
          </div>
        ) : recent.length === 0 ? (
          <p className="p-8 text-center text-sm text-slate-500">No bookings yet.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-5 py-3">Car</th>
                  <th className="px-5 py-3">Customer</th>
                  <th className="px-5 py-3">Pickup</th>
                  <th className="px-5 py-3">Total</th>
                  <th className="px-5 py-3">Payment</th>
                  <th className="px-5 py-3">Status</th>
                  <th className="px-5 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {recent.map((b) => (
                  <tr key={b.id} className="hover:bg-slate-50">
                    <td className="px-5 py-3">
                      <p className="font-semibold text-slate-900">{b.carName}</p>
                      <p className="text-xs text-slate-400">{b.carBrand} · #{b.id}</p>
                    </td>
                    <td className="px-5 py-3 text-slate-600">{b.userEmail}</td>
                    <td className="px-5 py-3 text-slate-600">{formatDateTime(b.pickupDatetime)}</td>
                    <td className="px-5 py-3 font-semibold text-slate-900">{inr(b.totalPrice)}</td>
                    <td className="px-5 py-3">
                      {b.paymentStatus ? (
                        <span className={`badge ${paymentStatusClasses(b.paymentStatus)}`}>{b.paymentStatus}</span>
                      ) : (
                        <span className="text-xs text-slate-400">—</span>
                      )}
                    </td>
                    <td className="px-5 py-3"><span className={`badge ${statusClasses(b.bookingStatus)}`}>{b.bookingStatus}</span></td>
                    <td className="px-5 py-3">
                      <div className="flex justify-end gap-2">
                        {b.bookingStatus === 'PENDING' && (
                          <>
                            <button onClick={() => act(b.id, 'confirm')} disabled={actingId === b.id} className="btn-success px-2.5 py-1.5 text-xs">
                              {actingId === b.id ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <CheckCircle2 className="h-3.5 w-3.5" />} Confirm
                            </button>
                            <button onClick={() => act(b.id, 'reject')} disabled={actingId === b.id} className="btn-danger px-2.5 py-1.5 text-xs">
                              <XCircle className="h-3.5 w-3.5" /> Reject
                            </button>
                          </>
                        )}
                        {b.bookingStatus === 'CONFIRMED' && (
                          <button onClick={() => act(b.id, 'complete')} disabled={actingId === b.id} className="btn-success px-2.5 py-1.5 text-xs">
                            <CheckCircle2 className="h-3.5 w-3.5" /> Complete
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  )
}
