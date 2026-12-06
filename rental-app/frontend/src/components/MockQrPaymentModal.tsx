import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertTriangle,
  CheckCircle2,
  Clock,
  Loader2,
  QrCode,
  RefreshCw,
  ShieldAlert,
  X,
  XCircle,
} from 'lucide-react'
import { apiPost, apiPostJson } from '../api/client'
import type { PaymentResponse } from '../types'
import { FALLBACK_CAR_IMAGE, formatDateTime, inr } from '../utils/format'

interface MockQrPaymentModalProps {
  session: PaymentResponse
  skipIntro?: boolean
  onClose: () => void
  onUpdated: (updated: PaymentResponse) => void
}

const PREP_MESSAGES = [
  'Preparing your payment...',
  'Generating payment session...',
  'Almost ready...',
]

export default function MockQrPaymentModal({
  session,
  skipIntro = false,
  onClose,
  onUpdated,
}: MockQrPaymentModalProps) {
  const [payment, setPayment] = useState<PaymentResponse>(session)
  const [preparing, setPreparing] = useState(!skipIntro && session.paymentStatus === 'PENDING')
  const [prepStep, setPrepStep] = useState(0)

  const [remainingSeconds, setRemainingSeconds] = useState<number>(() =>
    computeRemaining(session.expiresAt),
  )
  const [upiRef, setUpiRef] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [cancelling, setCancelling] = useState(false)
  const [retrying, setRetrying] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    setPayment(session)
    setRemainingSeconds(computeRemaining(session.expiresAt))
    setError('')
    setUpiRef('')
  }, [session])

  // Realistic 2.4s preparation animation
  useEffect(() => {
    if (!preparing) return
    const t1 = setTimeout(() => setPrepStep(1), 800)
    const t2 = setTimeout(() => setPrepStep(2), 1600)
    const t3 = setTimeout(() => setPreparing(false), 2400)
    return () => {
      clearTimeout(t1)
      clearTimeout(t2)
      clearTimeout(t3)
    }
  }, [preparing])

  // Live 5-minute countdown timer
  useEffect(() => {
    if (payment.paymentStatus !== 'PENDING') return
    const interval = setInterval(() => {
      const secs = computeRemaining(payment.expiresAt)
      setRemainingSeconds(secs)
      if (secs <= 0) {
        clearInterval(interval)
        apiPost<PaymentResponse>(`/api/payments/${payment.paymentId}/expire`)
          .then((updated) => {
            setPayment(updated)
            onUpdated(updated)
          })
          .catch(() => {
            setPayment((p) => ({
              ...p,
              paymentStatus: 'EXPIRED',
              bookingStatus: 'CANCELLED',
              failureReason: 'Payment session expired after 5 minutes.',
            }))
          })
      }
    }, 1000)
    return () => clearInterval(interval)
  }, [payment.paymentId, payment.paymentStatus, payment.expiresAt, onUpdated])

  const submitReference = async (e: React.FormEvent) => {
    e.preventDefault()
    setError('')
    const trimmed = upiRef.trim()
    if (!trimmed) {
      setError('Please enter a 12-digit numeric UPI Reference ID.')
      return
    }
    if (!/^[0-9]{12}$/.test(trimmed)) {
      setError('UPI Reference ID must contain exactly 12 numeric digits (e.g. 123456789012).')
      return
    }
    if (remainingSeconds <= 0) {
      setError('This payment session has expired. Please retry payment.')
      return
    }

    setSubmitting(true)
    try {
      const updated = await apiPostJson<PaymentResponse>(
        `/api/payments/${payment.paymentId}/submit`,
        { upiReferenceId: trimmed },
      )
      setPayment(updated)
      onUpdated(updated)
    } catch (err) {
      setError((err as Error).message || 'Could not process the mock payment.')
    } finally {
      setSubmitting(false)
    }
  }

  const cancelSession = async () => {
    setCancelling(true)
    setError('')
    try {
      const updated = await apiPost<PaymentResponse>(`/api/payments/${payment.paymentId}/cancel`)
      setPayment(updated)
      onUpdated(updated)
    } catch (err) {
      setError((err as Error).message || 'Could not cancel the payment session.')
    } finally {
      setCancelling(false)
    }
  }

  const retrySession = async () => {
    setRetrying(true)
    setError('')
    try {
      const fresh = await apiPost<PaymentResponse>(`/api/payments/retry/${payment.bookingId}`)
      setPayment(fresh)
      setRemainingSeconds(computeRemaining(fresh.expiresAt))
      setUpiRef('')
      setPreparing(true)
      setPrepStep(0)
      onUpdated(fresh)
    } catch (err) {
      setError((err as Error).message || 'Could not restart payment session.')
    } finally {
      setRetrying(false)
    }
  }

  const mins = String(Math.floor(remainingSeconds / 60)).padStart(2, '0')
  const secs = String(remainingSeconds % 60).padStart(2, '0')

  return (
    <div className="fixed inset-0 z-50 flex items-start justify-center overflow-y-auto bg-slate-900/60 p-4 py-8 backdrop-blur-sm">
      <div className="w-full max-w-2xl overflow-hidden rounded-2xl bg-white shadow-2xl ring-1 ring-slate-200 animate-slideUp">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-slate-100 px-6 py-4">
          <div className="flex items-center gap-2.5">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-brand-50 text-brand-600">
              <QrCode className="h-5 w-5" />
            </span>
            <div>
              <h2 className="text-lg font-bold text-slate-900">Mock QR Checkout</h2>
              <p className="text-xs text-slate-500">Booking #{payment.bookingId} · Session #{payment.paymentId}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
            aria-label="Close payment modal"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Warning Banner */}
        <div className="flex items-center justify-center gap-2 bg-amber-50 px-4 py-2.5 text-center text-xs font-extrabold tracking-wide text-amber-900 border-b border-amber-200">
          <ShieldAlert className="h-4 w-4 shrink-0 text-amber-700" />
          DEMO PAYMENT – NO REAL MONEY WILL BE TRANSFERRED
        </div>

        {/* Body */}
        <div className="p-6">
          {preparing ? (
            <div className="flex flex-col items-center justify-center py-14 text-center">
              <div className="relative flex h-16 w-16 items-center justify-center rounded-2xl bg-brand-50 text-brand-600">
                <Loader2 className="h-8 w-8 animate-spin" />
              </div>
              <p className="mt-5 text-lg font-bold text-slate-900">{PREP_MESSAGES[prepStep]}</p>
              <p className="mt-1 text-sm text-slate-500">
                Setting up your 5-minute demo QR session for {payment.carBrand} {payment.carName}
              </p>
              <div className="mt-6 h-1.5 w-56 overflow-hidden rounded-full bg-slate-100">
                <div
                  className="h-full rounded-full bg-brand-600 transition-all duration-700"
                  style={{ width: `${(prepStep + 1) * 33}%` }}
                />
              </div>
            </div>
          ) : payment.paymentStatus === 'SUCCESS' ? (
            <div className="space-y-5">
              <div className="flex flex-col items-center rounded-2xl bg-emerald-50 p-6 text-center ring-1 ring-emerald-200">
                <CheckCircle2 className="h-12 w-12 text-emerald-600" />
                <h3 className="mt-3 text-xl font-extrabold text-emerald-950">
                  Demo Payment Successful!
                </h3>
                <p className="mt-1 text-sm text-emerald-800">
                  Your booking #{payment.bookingId} is now <strong>{payment.bookingStatus}</strong>.
                </p>
              </div>

              <div className="flex items-center gap-4 rounded-xl border border-slate-200 p-4">
                <img
                  src={payment.carImageUrl || FALLBACK_CAR_IMAGE}
                  alt={payment.carName}
                  className="h-16 w-24 rounded-lg object-cover bg-slate-100"
                  onError={(e) => {
                    const img = e.currentTarget as HTMLImageElement
                    if (!img.dataset.fallbackApplied) {
                      img.dataset.fallbackApplied = 'true'
                      img.src = FALLBACK_CAR_IMAGE
                    }
                  }}
                />
                <div className="min-w-0 flex-1">
                  <p className="font-bold text-slate-900">{payment.carBrand} {payment.carName}</p>
                  <p className="text-xs text-slate-500">{payment.carModel}</p>
                  <p className="mt-1 text-xs text-slate-600">
                    {formatDateTime(payment.pickupDatetime)} → {formatDateTime(payment.returnDatetime)}
                  </p>
                </div>
                <div className="text-right">
                  <p className="text-xs text-slate-500">Total Paid (Demo)</p>
                  <p className="text-xl font-extrabold text-slate-900">{inr(payment.amount)}</p>
                </div>
              </div>

              <dl className="grid gap-3 rounded-xl bg-slate-50 p-4 text-sm sm:grid-cols-2">
                <DetailRow label="Booking ID" value={`#${payment.bookingId}`} />
                <DetailRow label="Booking Status" value={payment.bookingStatus} />
                <DetailRow label="Payment Method" value={`${payment.paymentMethod} (Simulated)`} />
                <DetailRow label="System Transaction ID" value={payment.transactionId || '—'} mono />
                <DetailRow label="Submitted Reference ID" value={payment.upiReferenceId || '—'} mono />
                <DetailRow label="Completed At" value={formatDateTime(payment.completedAt)} />
              </dl>

              <div className="flex flex-wrap gap-3 pt-2">
                <Link to="/user/bookings" onClick={onClose} className="btn-primary flex-1">
                  View My Bookings
                </Link>
                <Link to="/" onClick={onClose} className="btn-secondary flex-1">
                  Return to Home
                </Link>
              </div>
            </div>
          ) : payment.paymentStatus === 'EXPIRED' || payment.paymentStatus === 'CANCELLED' ? (
            <div className="space-y-5 text-center py-4">
              <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-full bg-red-50 text-red-600">
                <XCircle className="h-8 w-8" />
              </div>
              <div>
                <h3 className="text-xl font-bold text-slate-900">
                  {payment.paymentStatus === 'EXPIRED'
                    ? 'Payment Session Expired'
                    : 'Payment Cancelled'}
                </h3>
                <p className="mt-1 text-sm text-slate-600">
                  {payment.failureReason ||
                    'Your temporary slot reservation has been released. You can retry if the slot is still open.'}
                </p>
              </div>

              {error && (
                <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 ring-1 ring-red-200">
                  {error}
                </p>
              )}

              <div className="flex flex-wrap justify-center gap-3 pt-2">
                <button
                  type="button"
                  onClick={retrySession}
                  disabled={retrying}
                  className="btn-primary"
                >
                  {retrying ? <Loader2 className="h-4 w-4 animate-spin" /> : <RefreshCw className="h-4 w-4" />}
                  Retry Payment
                </button>
                <button type="button" onClick={onClose} className="btn-secondary">
                  Close
                </button>
              </div>
            </div>
          ) : (
            /* PENDING active QR session */
            <div className="grid gap-6 md:grid-cols-[220px_1fr]">
              {/* Static B&W Demo QR */}
              <div className="flex flex-col items-center rounded-2xl border border-slate-200 bg-slate-50 p-4 text-center">
                <StaticDemoQrSvg />
                <p className="mt-3 text-xs font-bold uppercase tracking-wider text-slate-700">
                  Static Demo QR
                </p>
                <p className="mt-1 text-[11px] leading-snug text-slate-500">
                  Simulated checkout only. No UPI app or bank API is connected.
                </p>

                <div
                  className={`mt-4 inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-bold ${
                    remainingSeconds <= 60
                      ? 'bg-red-100 text-red-700'
                      : 'bg-brand-50 text-brand-700'
                  }`}
                >
                  <Clock className="h-3.5 w-3.5" />
                  Expires in {mins}:{secs}
                </div>
              </div>

              {/* Details & UTR Submission */}
              <div className="space-y-4">
                <div className="rounded-xl bg-slate-50 p-3.5 text-sm ring-1 ring-slate-200/80">
                  <div className="flex items-center justify-between">
                    <span className="font-bold text-slate-900">
                      {payment.carBrand} {payment.carName}
                    </span>
                    <span className="text-lg font-extrabold text-brand-700">
                      {inr(payment.amount)}
                    </span>
                  </div>
                  <p className="mt-1 text-xs text-slate-600">
                    {formatDateTime(payment.pickupDatetime)} → {formatDateTime(payment.returnDatetime)}
                  </p>
                  <p className="mt-0.5 text-xs text-slate-500">
                    Booking #{payment.bookingId} · {payment.billableHours} billable hour
                    {payment.billableHours === 1 ? '' : 's'}
                  </p>
                </div>

                <div className="rounded-xl bg-blue-50/70 p-3 text-xs leading-relaxed text-slate-700 ring-1 ring-blue-100">
                  <p className="font-semibold text-slate-900">How this demo works:</p>
                  <p className="mt-0.5">
                    Enter any unique 12-digit sample numeric reference ID (for example{' '}
                    <code className="rounded bg-white px-1 py-0.5 font-mono text-slate-900">123456789012</code>)
                    to simulate payment confirmation. Entering a reference ID does not verify an actual UPI transfer.
                  </p>
                </div>

                <form onSubmit={submitReference} className="space-y-3">
                  <div>
                    <label htmlFor="upiRefInput" className="label">
                      Sample 12-Digit UPI Reference / UTR ID
                    </label>
                    <input
                      id="upiRefInput"
                      type="text"
                      inputMode="numeric"
                      maxLength={12}
                      value={upiRef}
                      onChange={(e) => setUpiRef(e.target.value)}
                      placeholder="e.g. 123456789012"
                      className="input font-mono tracking-wider"
                    />
                  </div>

                  {error && (
                    <div className="flex items-start gap-2 rounded-lg bg-red-50 px-3 py-2 text-xs text-red-700 ring-1 ring-red-200">
                      <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0" />
                      <span>{error}</span>
                    </div>
                  )}

                  <div className="flex flex-wrap gap-2.5 pt-1">
                    <button
                      type="submit"
                      disabled={submitting || cancelling}
                      className="btn-primary flex-1"
                    >
                      {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
                      Submit Demo Payment
                    </button>
                    <button
                      type="button"
                      onClick={cancelSession}
                      disabled={submitting || cancelling}
                      className="btn-secondary"
                    >
                      {cancelling && <Loader2 className="h-4 w-4 animate-spin" />}
                      Cancel
                    </button>
                  </div>
                </form>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  )
}

function DetailRow({ label, value, mono }: { label: string; value: string; mono?: boolean }) {
  return (
    <div>
      <dt className="text-xs text-slate-500">{label}</dt>
      <dd className={`font-semibold text-slate-900 ${mono ? 'font-mono text-xs' : ''}`}>{value}</dd>
    </div>
  )
}

function computeRemaining(expiresAtIso: string): number {
  const target = new Date(expiresAtIso).getTime()
  if (Number.isNaN(target)) return 0
  return Math.max(0, Math.floor((target - Date.now()) / 1000))
}

/**
 * Pure static black-and-white demo QR SVG (no external API or payment SDK).
 */
function StaticDemoQrSvg() {
  // 21x21 static deterministic QR-style demo pattern
  const matrix = [
    '111111101010101111111',
    '100000100101001000001',
    '101110101110101011101',
    '101110100100101011101',
    '101110101011001011101',
    '100000100010101000001',
    '111111101010101111111',
    '000000001101000000000',
    '101101110010110101101',
    '010010001101001010010',
    '110110110101101101101',
    '001001001010010010010',
    '101110110110101110101',
    '000000001001000101010',
    '111111100110101010110',
    '100000101001001101001',
    '101110101101101011011',
    '101110100110001100100',
    '101110101001101011101',
    '100000100110000100010',
    '111111101011011011011',
  ]

  return (
    <div className="rounded-xl bg-white p-3 ring-1 ring-slate-200">
      <svg
        viewBox="0 0 21 21"
        className="h-36 w-36"
        role="img"
        aria-label="Static Demo QR Code"
        shapeRendering="crispEdges"
      >
        <rect width="21" height="21" fill="#ffffff" />
        {matrix.map((row, y) =>
          row.split('').map((cell, x) =>
            cell === '1' ? <rect key={`${x}-${y}`} x={x} y={y} width="1" height="1" fill="#0f172a" /> : null,
          ),
        )}
      </svg>
    </div>
  )
}
