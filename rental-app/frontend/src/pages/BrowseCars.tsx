import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { Filter, RotateCcw, Search } from 'lucide-react'
import { apiGet } from '../api/client'
import type { Car } from '../types'
import CarCard from '../components/CarCard'

const FUEL_TYPES = ['Petrol', 'Diesel', 'Electric', 'CNG', 'Hybrid']
const PRICE_OPTIONS = [
  { label: 'Any price', value: '' },
  { label: 'Up to ₹60/hr', value: '60' },
  { label: 'Up to ₹80/hr', value: '80' },
  { label: 'Up to ₹100/hr', value: '100' },
  { label: 'Up to ₹150/hr', value: '150' },
]

export default function BrowseCars() {
  const [params] = useSearchParams()
  const [keyword, setKeyword] = useState(params.get('keyword') ?? '')
  const [fuelType, setFuelType] = useState('')
  const [maxPrice, setMaxPrice] = useState('')
  const [cars, setCars] = useState<Car[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    setLoading(true)
    setError('')
    const qs = new URLSearchParams()
    if (keyword.trim()) qs.set('keyword', keyword.trim())
    if (fuelType) qs.set('fuelType', fuelType)
    if (maxPrice) qs.set('maxPrice', maxPrice)
    const query = qs.toString()

    apiGet<Car[]>(`/api/cars${query ? `?${query}` : ''}`)
      .then((data) => {
        if (active) setCars(data)
      })
      .catch((err) => {
        if (active) setError(err.message || 'Could not load cars.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
    }
  }, [keyword, fuelType, maxPrice])

  const reset = () => {
    setKeyword('')
    setFuelType('')
    setMaxPrice('')
  }

  const hasFilters = keyword || fuelType || maxPrice

  return (
    <div className="mx-auto max-w-7xl px-4 py-10 sm:px-6">
      <div className="flex flex-col gap-2">
        <h1 className="text-3xl font-extrabold tracking-tight text-slate-900">Browse cars</h1>
        <p className="text-slate-600">Hourly rentals with clear, upfront pricing.</p>
      </div>

      <div className="card mt-6 p-4">
        <div className="grid gap-3 md:grid-cols-[1fr_auto_auto_auto]">
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="Search by brand, model or name…"
              className="input pl-9"
              aria-label="Search cars"
            />
          </div>

          <select value={fuelType} onChange={(e) => setFuelType(e.target.value)} className="input md:w-44" aria-label="Fuel type">
            <option value="">All fuel types</option>
            {FUEL_TYPES.map((f) => (
              <option key={f} value={f}>{f}</option>
            ))}
          </select>

          <select value={maxPrice} onChange={(e) => setMaxPrice(e.target.value)} className="input md:w-44" aria-label="Max price">
            {PRICE_OPTIONS.map((p) => (
              <option key={p.value} value={p.value}>{p.label}</option>
            ))}
          </select>

          <button onClick={reset} className="btn-secondary" disabled={!hasFilters}>
            <RotateCcw className="h-4 w-4" /> Reset
          </button>
        </div>
      </div>

      <div className="mt-6 flex items-center gap-2 text-sm text-slate-500">
        <Filter className="h-4 w-4" />
        {loading ? 'Searching…' : `${cars.length} car${cars.length === 1 ? '' : 's'} found`}
      </div>

      {error && (
        <div className="mt-4 rounded-lg bg-red-50 px-4 py-3 text-sm text-red-700 ring-1 ring-red-200">
          {error}
        </div>
      )}

      {loading ? (
        <div className="mt-6 grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
          {[0, 1, 2, 3, 4, 5].map((i) => (
            <div key={i} className="card h-80 animate-pulse bg-slate-100" />
          ))}
        </div>
      ) : cars.length > 0 ? (
        <div className="mt-6 grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
          {cars.map((car) => (
            <CarCard key={car.id} car={car} />
          ))}
        </div>
      ) : (
        <div className="mt-10 rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center">
          <p className="text-lg font-semibold text-slate-800">No cars match your filters</p>
          <p className="mt-1 text-sm text-slate-500">Try a different search term or reset the filters.</p>
          <button onClick={reset} className="btn-primary mt-5">
            <RotateCcw className="h-4 w-4" /> Reset filters
          </button>
        </div>
      )}
    </div>
  )
}
