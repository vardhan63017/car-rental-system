import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowRight, Fuel, Gauge, Star, Users } from 'lucide-react'
import { apiGet } from '../api/client'
import type { Car } from '../types'
import { FALLBACK_CAR_IMAGE, inr } from '../utils/format'

interface RecommendedCarsProps {
  carId: number
  pickupDatetime?: string
  returnDatetime?: string
}

export default function RecommendedCars({
  carId,
  pickupDatetime,
  returnDatetime,
}: RecommendedCarsProps) {
  const [cars, setCars] = useState<Car[]>([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let active = true
    setLoading(true)
    const qs = new URLSearchParams()
    if (pickupDatetime && returnDatetime) {
      qs.set('pickupDatetime', pickupDatetime)
      qs.set('returnDatetime', returnDatetime)
    }
    const query = qs.toString()
    apiGet<Car[]>(`/api/cars/${carId}/recommendations${query ? `?${query}` : ''}`)
      .then((list) => {
        if (active) setCars(list)
      })
      .catch(() => {
        if (active) setCars([])
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [carId, pickupDatetime, returnDatetime])

  if (!loading && cars.length === 0) return null

  return (
    <section className="mt-12">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h2 className="text-2xl font-extrabold tracking-tight text-slate-900">
            Recommended Cars for You
          </h2>
          <p className="mt-1 text-sm text-slate-500">
            Similar category, pricing, seating, and availability for your selected dates.
          </p>
        </div>
        <Link to="/cars" className="btn-secondary text-xs">
          Explore full fleet <ArrowRight className="h-3.5 w-3.5" />
        </Link>
      </div>

      {loading ? (
        <div className="mt-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          {[0, 1, 2, 3].map((i) => (
            <div key={i} className="card h-72 animate-pulse bg-slate-100" />
          ))}
        </div>
      ) : (
        <div className="mt-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          {cars.map((rec) => {
            const hasRating = (rec.reviewCount ?? 0) > 0
            return (
              <article key={rec.id} className="card group flex flex-col overflow-hidden transition hover:-translate-y-0.5 hover:shadow-lg">
                <Link to={`/cars/${rec.id}`} className="relative h-40 overflow-hidden bg-slate-100">
                  <img
                    src={rec.imageUrl || FALLBACK_CAR_IMAGE}
                    alt={`${rec.brand} ${rec.model}`}
                    loading="lazy"
                    className="h-full w-full object-cover transition duration-500 group-hover:scale-105"
                    onError={(e) => {
                      const img = e.currentTarget as HTMLImageElement
                      if (!img.dataset.fallbackApplied) {
                        img.dataset.fallbackApplied = 'true'
                        img.src = FALLBACK_CAR_IMAGE
                      }
                    }}
                  />
                  <span className="badge absolute left-2.5 top-2.5 bg-emerald-100 text-emerald-700">
                    Available
                  </span>
                  {rec.category && (
                    <span className="badge absolute right-2.5 top-2.5 bg-white/90 text-slate-700 backdrop-blur">
                      {rec.category}
                    </span>
                  )}
                </Link>

                <div className="flex flex-1 flex-col p-4">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <p className="text-[11px] font-semibold uppercase tracking-wide text-brand-600">
                        {rec.brand}
                      </p>
                      <h3 className="text-base font-bold text-slate-900">{rec.carName}</h3>
                      <p className="text-xs text-slate-500">{rec.model}</p>
                    </div>
                    {hasRating && (
                      <span className="inline-flex shrink-0 items-center gap-1 rounded-md bg-emerald-600 px-1.5 py-0.5 text-xs font-bold text-white">
                        {(rec.averageRating ?? 0).toFixed(1)} <Star className="h-3 w-3 fill-white" />
                      </span>
                    )}
                  </div>

                  {hasRating && (
                    <p className="mt-1 text-[11px] text-slate-500">
                      {rec.reviewCount} {rec.reviewCount === 1 ? 'review' : 'reviews'}
                    </p>
                  )}

                  <div className="mt-3 flex flex-wrap gap-x-3 gap-y-1 text-xs text-slate-600">
                    <span className="inline-flex items-center gap-1">
                      <Users className="h-3.5 w-3.5 text-slate-400" /> {rec.seatingCapacity}
                    </span>
                    <span className="inline-flex items-center gap-1">
                      <Fuel className="h-3.5 w-3.5 text-slate-400" /> {rec.fuelType}
                    </span>
                    <span className="inline-flex items-center gap-1">
                      <Gauge className="h-3.5 w-3.5 text-slate-400" /> {rec.transmission}
                    </span>
                  </div>

                  <div className="mt-auto flex items-center justify-between pt-4">
                    <p className="text-slate-900">
                      <span className="text-lg font-bold">{inr(rec.pricePerHour)}</span>
                      <span className="text-xs text-slate-500">/hr</span>
                    </p>
                    <Link to={`/cars/${rec.id}`} className="btn-primary px-3 py-1.5 text-xs">
                      View Details
                    </Link>
                  </div>
                </div>
              </article>
            )
          })}
        </div>
      )}
    </section>
  )
}
