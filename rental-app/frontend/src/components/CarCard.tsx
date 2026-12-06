import { Link } from 'react-router-dom'
import { Fuel, Gauge, Star, Users } from 'lucide-react'
import type { Car } from '../types'
import { FALLBACK_CAR_IMAGE, inr } from '../utils/format'

export default function CarCard({ car }: { car: Car }) {
  const hasReviews = (car.reviewCount ?? 0) > 0

  return (
    <article className="card group overflow-hidden transition hover:-translate-y-0.5 hover:shadow-lg">
      <Link to={`/cars/${car.id}`} className="block relative h-44 overflow-hidden bg-slate-100">
        <img
          src={car.imageUrl || FALLBACK_CAR_IMAGE}
          alt={`${car.brand} ${car.model}`}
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
        <span
          className={`badge absolute left-3 top-3 ${
            car.active ? 'bg-emerald-100 text-emerald-700' : 'bg-slate-200 text-slate-600'
          }`}
        >
          {car.active ? 'Available' : 'Unavailable'}
        </span>
        {car.category && (
          <span className="badge absolute right-3 top-3 bg-white/90 text-slate-700 backdrop-blur">
            {car.category}
          </span>
        )}
      </Link>

      <div className="p-5">
        <div className="flex items-start justify-between gap-2">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wide text-brand-600">{car.brand}</p>
            <Link to={`/cars/${car.id}`} className="mt-0.5 block text-lg font-bold text-slate-900 hover:text-brand-700">
              {car.carName}
            </Link>
            <p className="text-sm text-slate-500">
              {car.model}{car.manufacturingYear ? ` · ${car.manufacturingYear}` : ''}
            </p>
          </div>
          {hasReviews && (
            <span className="inline-flex shrink-0 items-center gap-1 rounded-lg bg-emerald-600 px-2 py-0.5 text-xs font-bold text-white">
              {(car.averageRating ?? 0).toFixed(1)} <Star className="h-3 w-3 fill-white" />
            </span>
          )}
        </div>

        <div className="mt-4 flex flex-wrap gap-x-4 gap-y-2 text-sm text-slate-600">
          <span className="inline-flex items-center gap-1.5">
            <Fuel className="h-4 w-4 text-slate-400" /> {car.fuelType}
          </span>
          <span className="inline-flex items-center gap-1.5">
            <Gauge className="h-4 w-4 text-slate-400" /> {car.transmission}
          </span>
          <span className="inline-flex items-center gap-1.5">
            <Users className="h-4 w-4 text-slate-400" /> {car.seatingCapacity} seats
          </span>
        </div>

        <div className="mt-5 flex items-center justify-between">
          <p className="text-slate-900">
            <span className="text-xl font-bold">{inr(car.pricePerHour)}</span>
            <span className="text-sm font-medium text-slate-500">/hour</span>
          </p>
          <Link to={`/cars/${car.id}`} className="btn-primary">
            View Details
          </Link>
        </div>
      </div>
    </article>
  )
}
