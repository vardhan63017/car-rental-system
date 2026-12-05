import { useCallback, useEffect, useState } from 'react'
import { CalendarCheck, Loader2, Mail, Phone, Users, X } from 'lucide-react'
import { apiGet } from '../api/client'
import type { Booking, UserProfile } from '../types'
import { formatDate, formatDateTime, inr, statusClasses } from '../utils/format'

export default function AdminCustomers() {
  const [customers, setCustomers] = useState<UserProfile[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const [selected, setSelected] = useState<UserProfile | null>(null)
  const [bookings, setBookings] = useState<Booking[]>([])
  const [bookingsLoading, setBookingsLoading] = useState(false)

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const data = await apiGet<UserProfile[]>('/api/admin/customers')
      setCustomers(data)
    } catch (err) {
      setError((err as Error).message || 'Could not load customers.')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const viewBookings = async (customer: UserProfile) => {
    setSelected(customer)
    setBookings([])
    setBookingsLoading(true)
    try {
      const data = await apiGet<Booking[]>(`/api/admin/customers/${customer.id}/bookings`)
      setBookings(data)
    } catch (err) {
      setError((err as Error).message || 'Could not load customer bookings.')
    } finally {
      setBookingsLoading(false)
    }
  }

  return (
    <div>
      <div>
        <h1 className="text-2xl font-extrabold tracking-tight text-slate-900">Customers</h1>
        <p className="text-sm text-slate-500">Everyone who has registered with Rentaly.</p>
      </div>

      {error && <div className="mt-4 rounded-lg bg-red-50 px-4 py-3 text-sm text-red-700 ring-1 ring-red-200">{error}</div>}

      <div className="card mt-6 overflow-hidden">
        {loading ? (
          <div className="space-y-2 p-5">
            {[0, 1, 2, 3].map((i) => <div key={i} className="h-14 animate-pulse rounded-lg bg-slate-100" />)}
          </div>
        ) : customers.length === 0 ? (
          <div className="p-12 text-center">
            <Users className="mx-auto h-10 w-10 text-slate-300" />
            <p className="mt-3 text-sm text-slate-500">No customers have registered yet.</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-5 py-3">Name</th>
                  <th className="px-5 py-3">Email</th>
                  <th className="px-5 py-3">Phone</th>
                  <th className="px-5 py-3">Joined</th>
                  <th className="px-5 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {customers.map((c) => (
                  <tr key={c.id} className="hover:bg-slate-50">
                    <td className="px-5 py-3">
                      <div className="flex items-center gap-3">
                        <span className="flex h-9 w-9 items-center justify-center rounded-full bg-brand-600 text-sm font-bold text-white">
                          {c.fullName?.charAt(0).toUpperCase() ?? 'U'}
                        </span>
                        <span className="font-semibold text-slate-900">{c.fullName}</span>
                      </div>
                    </td>
                    <td className="px-5 py-3 text-slate-600">
                      <span className="inline-flex items-center gap-1.5"><Mail className="h-3.5 w-3.5 text-slate-400" /> {c.email}</span>
                    </td>
                    <td className="px-5 py-3 text-slate-600">
                      <span className="inline-flex items-center gap-1.5"><Phone className="h-3.5 w-3.5 text-slate-400" /> {c.phone || '—'}</span>
                    </td>
                    <td className="px-5 py-3 text-slate-600">{formatDate(c.createdAt)}</td>
                    <td className="px-5 py-3 text-right">
                      <button onClick={() => viewBookings(c)} className="btn-secondary px-2.5 py-1.5 text-xs">
                        <CalendarCheck className="h-3.5 w-3.5" /> Bookings
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {selected && (
        <div className="fixed inset-0 z-50 flex items-start justify-center overflow-y-auto bg-slate-900/50 p-4 py-10">
          <div className="w-full max-w-2xl rounded-2xl bg-white shadow-2xl">
            <div className="flex items-center justify-between border-b border-slate-100 px-6 py-4">
              <div>
                <h2 className="text-lg font-bold text-slate-900">{selected.fullName}</h2>
                <p className="text-xs text-slate-500">{selected.email}</p>
              </div>
              <button onClick={() => setSelected(null)} className="rounded p-1 text-slate-500 hover:bg-slate-100" aria-label="Close">
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="max-h-[70vh] overflow-y-auto p-6">
              {bookingsLoading ? (
                <div className="flex items-center justify-center py-10 text-slate-500">
                  <Loader2 className="mr-2 h-5 w-5 animate-spin" /> Loading bookings…
                </div>
              ) : bookings.length === 0 ? (
                <p className="py-10 text-center text-sm text-slate-500">This customer has no bookings.</p>
              ) : (
                <ul className="space-y-3">
                  {bookings.map((b) => (
                    <li key={b.id} className="rounded-xl border border-slate-200 p-4">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <p className="font-semibold text-slate-900">{b.carBrand} {b.carName}</p>
                        <span className={`badge ${statusClasses(b.bookingStatus)}`}>{b.bookingStatus}</span>
                      </div>
                      <p className="mt-1 text-sm text-slate-600">
                        {formatDateTime(b.pickupDatetime)} → {formatDateTime(b.returnDatetime)}
                      </p>
                      <p className="mt-1 text-sm font-semibold text-slate-900">{inr(b.totalPrice)}</p>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
