import { useCallback, useEffect, useState } from 'react'
import { CalendarCheck, CheckCircle2, Loader2, XCircle } from 'lucide-react'
import { apiGet, apiPost } from '../api/client'
import type { Booking, BookingStatus } from '../types'
import { formatDateTime, inr, paymentStatusClasses, statusClasses } from '../utils/format'

const FILTERS: { label: string; value: 'ALL' | BookingStatus }[] = [
  { label: 'All', value: 'ALL' },
  { label: 'Pending', value: 'PENDING' },
  { label: 'Confirmed', value: 'CONFIRMED' },
  { label: 'Completed', value: 'COMPLETED' },
  { label: 'Cancelled', value: 'CANCELLED' },
  { label: 'Rejected', value: 'REJECTED' },
]

export default function AdminBookings() {
  const [bookings, setBookings] = useState<Booking[]>([])
  const [loading, setLoading] = useState(true)
  const [filter, setFilter] = useState<'ALL' | BookingStatus>('ALL')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [actingId, setActingId] = useState<number | null>(null)

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const data = await apiGet<Booking[]>('/api/admin/bookings')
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

  const visible = filter === 'ALL' ? bookings : bookings.filter((b) => b.bookingStatus === filter)

  return (
    <div>
      <div>
        <h1 className="text-2xl font-extrabold tracking-tight text-slate-900">Bookings</h1>
        <p className="text-sm text-slate-500">Approve, reject and complete customer bookings.</p>
      </div>

      <div className="mt-5 flex flex-wrap gap-2">
        {FILTERS.map((f) => (
          <button
            key={f.value}
            onClick={() => setFilter(f.value)}
            className={`rounded-full px-4 py-1.5 text-sm font-medium transition ${
              filter === f.value ? 'bg-brand-600 text-white' : 'bg-white text-slate-600 ring-1 ring-slate-200 hover:bg-slate-50'
            }`}
          >
            {f.label}
          </button>
        ))}
      </div>

      {error && <div className="mt-4 rounded-lg bg-red-50 px-4 py-3 text-sm text-red-700 ring-1 ring-red-200">{error}</div>}
      {notice && <div className="mt-4 rounded-lg bg-emerald-50 px-4 py-3 text-sm text-emerald-700 ring-1 ring-emerald-200">{notice}</div>}

      <div className="card mt-6 overflow-hidden">
        {loading ? (
          <div className="space-y-2 p-5">
            {[0, 1, 2, 3].map((i) => <div key={i} className="h-14 animate-pulse rounded-lg bg-slate-100" />)}
          </div>
        ) : visible.length === 0 ? (
          <div className="p-12 text-center">
            <CalendarCheck className="mx-auto h-10 w-10 text-slate-300" />
            <p className="mt-3 text-sm text-slate-500">No bookings match this filter.</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-5 py-3">Car</th>
                  <th className="px-5 py-3">Customer</th>
                  <th className="px-5 py-3">Schedule</th>
                  <th className="px-5 py-3">Hours</th>
                  <th className="px-5 py-3">Total</th>
                  <th className="px-5 py-3">Payment</th>
                  <th className="px-5 py-3">Status</th>
                  <th className="px-5 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {visible.map((b) => (
                  <tr key={b.id} className="hover:bg-slate-50">
                    <td className="px-5 py-3">
                      <p className="font-semibold text-slate-900">{b.carName}</p>
                      <p className="text-xs text-slate-400">{b.carBrand} · #{b.id}</p>
                    </td>
                    <td className="px-5 py-3 text-slate-600">{b.userEmail}</td>
                    <td className="px-5 py-3 text-slate-600">
                      <p>{formatDateTime(b.pickupDatetime)}</p>
                      <p className="text-xs text-slate-400">→ {formatDateTime(b.returnDatetime)}</p>
                    </td>
                    <td className="px-5 py-3 text-slate-600">{b.billableHours}</td>
                    <td className="px-5 py-3 font-semibold text-slate-900">{inr(b.totalPrice)}</td>
                    <td className="px-5 py-3">
                      {b.paymentStatus ? (
                        <>
                          <span className={`badge ${paymentStatusClasses(b.paymentStatus)}`}>{b.paymentStatus}</span>
                          {b.upiReferenceId && (
                            <p className="mt-1 text-[11px] text-slate-400">UPI {b.upiReferenceId}</p>
                          )}
                        </>
                      ) : (
                        <span className="text-xs text-slate-400">Not initiated</span>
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
                        {(b.bookingStatus === 'COMPLETED' || b.bookingStatus === 'CANCELLED' || b.bookingStatus === 'REJECTED') && (
                          <span className="text-xs text-slate-400">No action</span>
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
