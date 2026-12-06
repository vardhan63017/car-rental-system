import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import {
  ArrowLeft,
  Calendar,
  CalendarCheck,
  Car as CarIcon,
  CheckCircle2,
  Fuel,
  Gauge,
  Loader2,
  QrCode,
  Star,
  Tag,
  Users,
} from 'lucide-react'
import { apiGet, apiPostJson } from '../api/client'
import type { BookedSlot, Car, CarImage, PaymentResponse } from '../types'
import { useAuth } from '../context/AuthContext'
import BookingCalendar from '../components/BookingCalendar'
import VehicleGallery from '../components/VehicleGallery'
import CarReviewsSection from '../components/CarReviewsSection'
import RecommendedCars from '../components/RecommendedCars'
import MockQrPaymentModal from '../components/MockQrPaymentModal'
import { formatDateTime, inr } from '../utils/format'

const TIMES = Array.from({ length: 15 }, (_, i) => {
  const h = 8 + i
  return `${String(h).padStart(2, '0')}:00`
})

function tomorrowIso(): string {
  const d = new Date()
  d.setDate(d.getDate() + 1)
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

export default function CarDetails() {
  const { id } = useParams<{ id: string }>()
  const { user } = useAuth()
  const navigate = useNavigate()

  const [car, setCar] = useState<Car | null>(null)
  const [images, setImages] = useState<CarImage[]>([])
  const [slots, setSlots] = useState<BookedSlot[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const [pickupDate, setPickupDate] = useState(tomorrowIso())
  const [pickupTime, setPickupTime] = useState('10:00')
  const [returnDate, setReturnDate] = useState(tomorrowIso())
  const [returnTime, setReturnTime] = useState('13:00')

  const [submitting, setSubmitting] = useState(false)
  const [formError, setFormError] = useState('')
  const [paymentSession, setPaymentSession] = useState<PaymentResponse | null>(null)
  const [confirmedMsg, setConfirmedMsg] = useState('')

  const loadCar = useCallback(async () => {
    if (!id) return
    try {
      const data = await apiGet<Car>(`/api/cars/${id}`)
      setCar(data)
    } catch (err) {
      setError((err as Error).message || 'Car not found.')
    }
  }, [id])

  const loadSlots = useCallback(async () => {
    if (!id) return
    try {
      const data = await apiGet<BookedSlot[]>(`/api/cars/${id}/booked-slots`)
      setSlots(data)
    } catch {
      setSlots([])
    }
  }, [id])

  useEffect(() => {
    if (!id) return
    let active = true
    setLoading(true)
    setError('')
    setFormError('')
    setConfirmedMsg('')
    setPaymentSession(null)

    Promise.all([
      apiGet<Car>(`/api/cars/${id}`),
      apiGet<CarImage[]>(`/api/cars/${id}/images`).catch(() => []),
    ])
      .then(([carData, imgData]) => {
        if (!active) return
        setCar(carData)
        setImages(imgData)
      })
      .catch((err) => {
        if (active) setError(err.message || 'Car not found.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    loadSlots()
    return () => {
      active = false
    }
  }, [id, loadSlots])

  const pickupIso = `${pickupDate}T${pickupTime}:00`
  const returnIso = `${returnDate}T${returnTime}:00`
  const pickup = new Date(pickupIso)
  const ret = new Date(returnIso)
  const validRange = !Number.isNaN(pickup.getTime()) && !Number.isNaN(ret.getTime()) && ret > pickup
  const hours = validRange ? (ret.getTime() - pickup.getTime()) / 3_600_000 : 0
  const daysApprox = hours / 24
  const billable = validRange ? Math.max(1, Math.ceil(hours)) : 0
  const total = car ? billable * car.pricePerHour : 0

  const selectDate = (iso: string) => {
    setPickupDate(iso)
    if (returnDate < iso) setReturnDate(iso)
  }

  const bookOrder = async (e: React.FormEvent) => {
    e.preventDefault()
    setFormError('')
    setConfirmedMsg('')

    if (!user) {
      navigate('/login', { state: { from: `/cars/${id}` } })
      return
    }
    if (user.role !== 'USER') {
      setFormError('Only customer accounts can book cars. Please log in as a customer.')
      return
    }
    if (!validRange) {
      setFormError('Return date/time must be after the pickup date/time.')
      return
    }
    if (pickup.getTime() < Date.now()) {
      setFormError('Pickup time cannot be in the past.')
      return
    }

    setSubmitting(true)
    try {
      const session = await apiPostJson<PaymentResponse>('/api/payments/initiate', {
        carId: car?.id,
        pickupDatetime: pickupIso,
        returnDatetime: returnIso,
      })
      setPaymentSession(session)
      await loadSlots()
    } catch (err) {
      setFormError((err as Error).message || 'Could not start booking payment session.')
    } finally {
      setSubmitting(false)
    }
  }

  const handlePaymentUpdated = (updated: PaymentResponse) => {
    setPaymentSession(updated)
    if (updated.paymentStatus === 'SUCCESS') {
      setConfirmedMsg(
        `Booking #${updated.bookingId} confirmed! Transaction ID: ${updated.transactionId}`,
      )
    }
    loadSlots()
  }

  if (loading) {
    return (
      <div className="mx-auto max-w-7xl px-4 py-16 sm:px-6">
        <div className="card h-96 animate-pulse bg-slate-100" />
      </div>
    )
  }

  if (error || !car) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-20 text-center sm:px-6">
        <p className="text-lg font-semibold text-slate-800">{error || 'Car not found.'}</p>
        <Link to="/cars" className="btn-primary mt-5">Back to cars</Link>
      </div>
    )
  }

  const carTitle = `${car.brand} ${car.carName}`
  const hasRating = (car.reviewCount ?? 0) > 0

  return (
    <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6">
      <Link to="/cars" className="inline-flex items-center gap-1 text-sm font-medium text-slate-500 hover:text-brand-700">
        <ArrowLeft className="h-4 w-4" /> Back to cars
      </Link>

      <div className="mt-4 grid gap-8 lg:grid-cols-[1.4fr_1fr]">
        {/* Left: Vehicle Gallery & Specifications */}
        <div>
          <VehicleGallery
            images={images}
            carTitle={carTitle}
            fallbackImageUrl={car.imageUrl}
          />

          <div className="mt-6">
            <div className="flex flex-wrap items-center gap-2.5">
              <span className="badge bg-brand-50 text-brand-700 ring-1 ring-brand-100">{car.brand}</span>
              {car.category && (
                <span className="badge bg-slate-100 text-slate-700 ring-1 ring-slate-200">{car.category}</span>
              )}
              <span className={`badge ${car.active ? 'bg-emerald-100 text-emerald-700' : 'bg-slate-200 text-slate-600'}`}>
                {car.active ? 'Available' : 'Unavailable'}
              </span>
              {hasRating && (
                <a
                  href="#reviews"
                  className="inline-flex items-center gap-1 rounded-full bg-emerald-600 px-2.5 py-0.5 text-xs font-bold text-white hover:bg-emerald-700"
                >
                  {(car.averageRating ?? 0).toFixed(1)} <Star className="h-3 w-3 fill-white" />
                  <span className="ml-0.5 font-medium opacity-90">({car.reviewCount})</span>
                </a>
              )}
            </div>

            <h1 className="mt-2.5 text-3xl font-extrabold tracking-tight text-slate-900">{car.carName}</h1>
            <p className="text-slate-500">
              {car.model}
              {car.manufacturingYear ? ` · ${car.manufacturingYear}` : ''}
              {car.registrationNumber ? ` · Reg: ${car.registrationNumber}` : ''}
            </p>
            <div className="mt-2 flex flex-wrap items-baseline gap-x-4 gap-y-1">
              <p className="text-2xl font-bold text-brand-700">
                {inr(car.pricePerHour)}<span className="text-base font-medium text-slate-500">/hour</span>
              </p>
              <p className="text-sm text-slate-500">
                ({inr(car.pricePerHour * 24)} / 24-hr day equivalent)
              </p>
            </div>

            <p className="mt-4 leading-relaxed text-slate-600">{car.description}</p>

            <div className="mt-6 grid grid-cols-2 gap-3.5 sm:grid-cols-3">
              <Spec icon={CarIcon} label="Manufacturer" value={car.brand} />
              <Spec icon={Tag} label="Category" value={car.category || 'Standard'} />
              <Spec icon={Users} label="Seats" value={`${car.seatingCapacity} seats`} />
              <Spec icon={Fuel} label="Fuel Type" value={car.fuelType} />
              <Spec icon={Gauge} label="Transmission" value={car.transmission} />
              {car.manufacturingYear ? (
                <Spec icon={Calendar} label="Year" value={String(car.manufacturingYear)} />
              ) : null}
              {car.mileage ? (
                <Spec icon={Gauge} label="Mileage" value={car.mileage} />
              ) : null}
            </div>

            {slots.length > 0 && (
              <div className="mt-6 rounded-xl bg-slate-100 p-4">
                <p className="text-sm font-semibold text-slate-700">Upcoming occupied slots</p>
                <ul className="mt-2 space-y-1 text-sm text-slate-600">
                  {slots.slice(0, 5).map((s, i) => (
                    <li key={i} className="flex items-center gap-2">
                      <CalendarCheck className="h-4 w-4 text-slate-400" />
                      {formatDateTime(s.start)} → {formatDateTime(s.end)}
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </div>
        </div>

        {/* Right: Rental Information & Booking Panel */}
        <div className="lg:sticky lg:top-20 lg:self-start">
          <form onSubmit={bookOrder} className="card p-5">
            <h2 className="text-lg font-bold text-slate-900">Book this car</h2>
            <p className="text-sm text-slate-500">Choose your dates and proceed to simulated QR checkout.</p>

            <div className="mt-4">
              <BookingCalendar bookedSlots={slots} selectedDate={pickupDate} onSelectDate={selectDate} />
            </div>

            <div className="mt-4 grid grid-cols-2 gap-3">
              <div>
                <label className="label" htmlFor="pickupTime">Pickup time</label>
                <select id="pickupTime" value={pickupTime} onChange={(e) => setPickupTime(e.target.value)} className="input">
                  {TIMES.map((t) => <option key={t} value={t}>{t}</option>)}
                </select>
              </div>
              <div>
                <label className="label" htmlFor="returnTime">Return time</label>
                <select id="returnTime" value={returnTime} onChange={(e) => setReturnTime(e.target.value)} className="input">
                  {TIMES.map((t) => <option key={t} value={t}>{t}</option>)}
                </select>
              </div>
              <div>
                <label className="label" htmlFor="pickupDate">Pickup date</label>
                <input id="pickupDate" type="date" value={pickupDate} onChange={(e) => selectDate(e.target.value)} className="input" />
              </div>
              <div>
                <label className="label" htmlFor="returnDate">Return date</label>
                <input
                  id="returnDate"
                  type="date"
                  value={returnDate}
                  min={pickupDate}
                  onChange={(e) => setReturnDate(e.target.value)}
                  className="input"
                />
              </div>
            </div>

            <div className="mt-4 space-y-1.5 rounded-xl bg-slate-50 p-3.5 text-sm">
              <Row label="Rental rate" value={`${inr(car.pricePerHour)} / hr`} />
              <Row
                label="Duration"
                value={
                  validRange
                    ? daysApprox >= 1
                      ? `${hours.toFixed(1)} h (~${daysApprox.toFixed(1)} days)`
                      : `${hours.toFixed(1)} h`
                    : '—'
                }
              />
              <Row label="Billable hours (min 1)" value={validRange ? `${billable}` : '—'} />
              <Row label="Additional charges" value="₹0 (None)" />
              <div className="my-1 border-t border-slate-200" />
              <Row label="Estimated total" value={inr(total)} strong />
            </div>

            {formError && (
              <p className="mt-3 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 ring-1 ring-red-200">{formError}</p>
            )}
            {confirmedMsg && (
              <div className="mt-3 rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700 ring-1 ring-emerald-200">
                <p className="flex items-center gap-1.5 font-medium">
                  <CheckCircle2 className="h-4 w-4 shrink-0" /> {confirmedMsg}
                </p>
                <Link to="/user/bookings" className="mt-1 inline-block font-semibold underline">
                  Go to My Bookings
                </Link>
              </div>
            )}

            {!car.active ? (
              <button type="button" disabled className="btn-secondary mt-4 w-full">
                Currently unavailable
              </button>
            ) : user?.role === 'ADMIN' ? (
              <p className="mt-4 rounded-lg bg-amber-50 px-3 py-2 text-sm text-amber-800 ring-1 ring-amber-200">
                You are logged in as an admin. Booking is available to customer accounts only.
              </p>
            ) : (
              <button type="submit" disabled={submitting || !validRange} className="btn-primary mt-4 w-full">
                {submitting ? <Loader2 className="h-4 w-4 animate-spin" /> : <QrCode className="h-4 w-4" />}
                {user ? 'Book Order' : 'Login to Book Order'}
              </button>
            )}
          </form>
        </div>
      </div>

      {/* Reviews, Rating Distribution & Customer Satisfaction */}
      <CarReviewsSection
        carId={car.id}
        carTitle={carTitle}
        isAuthenticated={!!user}
        onReviewsUpdated={loadCar}
      />

      {/* Related Car Recommendations */}
      <RecommendedCars
        carId={car.id}
        pickupDatetime={validRange ? pickupIso : undefined}
        returnDatetime={validRange ? returnIso : undefined}
      />

      {/* Mock QR Payment Modal */}
      {paymentSession && (
        <MockQrPaymentModal
          session={paymentSession}
          onClose={() => setPaymentSession(null)}
          onUpdated={handlePaymentUpdated}
        />
      )}
    </div>
  )
}

function Spec({ icon: Icon, label, value }: { icon: typeof Users; label: string; value: string }) {
  return (
    <div className="flex items-center gap-3 rounded-xl bg-white p-3 ring-1 ring-slate-200">
      <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-brand-50 text-brand-600">
        <Icon className="h-4 w-4" />
      </span>
      <div className="min-w-0">
        <p className="text-xs text-slate-500">{label}</p>
        <p className="truncate text-sm font-semibold text-slate-900">{value}</p>
      </div>
    </div>
  )
}

function Row({ label, value, strong }: { label: string; value: string; strong?: boolean }) {
  return (
    <div className="flex items-center justify-between">
      <span className={strong ? 'font-semibold text-slate-900' : 'text-slate-500'}>{label}</span>
      <span className={strong ? 'text-lg font-bold text-brand-700' : 'font-medium text-slate-800'}>{value}</span>
    </div>
  )
}
