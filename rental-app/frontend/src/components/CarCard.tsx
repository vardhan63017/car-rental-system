import { Link } from 'react-router-dom'
import { Fuel, Gauge, Users } from 'lucide-react'
import type { Car } from '../types'
import { inr } from '../utils/format'

export default function CarCard({ car }: { car: Car }) {
  return (
    <article className="card group overflow-hidden transition hover:-translate-y-0.5 hover:shadow-lg">
      <div className="relative h-44 overflow-hidden bg-slate-100">
        <img
          src={car.imageUrl}
          alt={`${car.brand} ${car.model}`}
          loading="lazy"
          className="h-full w-full object-cover transition duration-500 group-hover:scale-105"
          onError={(e) => {
            ;(e.currentTarget as HTMLImageElement).src =
              'https://images.unsplash.com/photo-1503376780353-7e6692767b70?auto=format&fit=crop&w=800&q=80'
          }}
        />
        <span
          className={`badge absolute left-3 top-3 ${
            car.active ? 'bg-emerald-100 text-emerald-700' : 'bg-slate-200 text-slate-600'
          }`}
        >
          {car.active ? 'Available' : 'Unavailable'}
        </span>
      </div>

      <div className="p-5">
        <p className="text-xs font-semibold uppercase tracking-wide text-brand-600">{car.brand}</p>
        <h3 className="mt-0.5 text-lg font-bold text-slate-900">{car.carName}</h3>
        <p className="text-sm text-slate-500">{car.model}</p>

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
