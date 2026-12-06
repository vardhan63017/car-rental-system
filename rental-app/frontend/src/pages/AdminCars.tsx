import { useCallback, useEffect, useState } from 'react'
import { Loader2, Pencil, Plus, Trash2, X } from 'lucide-react'
import { apiDelete, apiGet, apiPostJson, apiPutJson } from '../api/client'
import type { Car, CarFormValues } from '../types'
import { FALLBACK_CAR_IMAGE, inr } from '../utils/format'

const EMPTY: CarFormValues = {
  carName: '',
  brand: '',
  model: '',
  registrationNumber: '',
  description: '',
  pricePerHour: 50,
  imageUrl: '',
  seatingCapacity: 5,
  fuelType: 'Petrol',
  transmission: 'Manual',
  category: 'Hatchback',
  manufacturingYear: new Date().getFullYear(),
  mileage: '',
  active: true,
}

const CATEGORIES = [
  'Hatchback',
  'Compact SUV',
  'Mid-Size SUV',
  'Full-Size SUV',
  'Off-Road SUV',
  'Sedan',
  'Luxury Sedan',
  'MPV',
]

export default function AdminCars() {
  const [cars, setCars] = useState<Car[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const [open, setOpen] = useState(false)
  const [editing, setEditing] = useState<Car | null>(null)
  const [form, setForm] = useState<CarFormValues>(EMPTY)
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState('')
  const [deletingId, setDeletingId] = useState<number | null>(null)

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const data = await apiGet<Car[]>('/api/admin/cars')
      setCars(data)
    } catch (err) {
      setError((err as Error).message || 'Could not load cars.')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const openCreate = () => {
    setEditing(null)
    setForm(EMPTY)
    setFormError('')
    setOpen(true)
  }

  const openEdit = (car: Car) => {
    setEditing(car)
    setForm({
      carName: car.carName,
      brand: car.brand,
      model: car.model,
      registrationNumber: car.registrationNumber,
      description: car.description,
      pricePerHour: Number(car.pricePerHour),
      imageUrl: car.imageUrl,
      seatingCapacity: car.seatingCapacity,
      fuelType: car.fuelType,
      transmission: car.transmission,
      category: car.category ?? 'Hatchback',
      manufacturingYear: car.manufacturingYear ?? '',
      mileage: car.mileage ?? '',
      active: car.active,
    })
    setFormError('')
    setOpen(true)
  }

  const set = <K extends keyof CarFormValues>(key: K, value: CarFormValues[K]) =>
    setForm((f) => ({ ...f, [key]: value }))

  const save = async (e: React.FormEvent) => {
    e.preventDefault()
    setFormError('')
    setSaving(true)
    const payload = {
      ...form,
      pricePerHour: Number(form.pricePerHour),
      seatingCapacity: Number(form.seatingCapacity),
      manufacturingYear: form.manufacturingYear ? Number(form.manufacturingYear) : null,
      mileage: form.mileage?.trim() || null,
      category: form.category?.trim() || null,
    }
    try {
      if (editing) {
        await apiPutJson(`/api/admin/cars/${editing.id}`, payload)
        setNotice('Car updated.')
      } else {
        await apiPostJson('/api/admin/cars', payload)
        setNotice('Car added.')
      }
      setOpen(false)
      await load()
    } catch (err) {
      setFormError((err as Error).message || 'Could not save the car.')
    } finally {
      setSaving(false)
    }
  }

  const remove = async (car: Car) => {
    if (!window.confirm(`Delete ${car.brand} ${car.carName}? This cannot be undone.`)) return
    setDeletingId(car.id)
    setError('')
    setNotice('')
    try {
      await apiDelete(`/api/admin/cars/${car.id}`)
      setNotice('Car deleted.')
      await load()
    } catch (err) {
      setError((err as Error).message || 'Could not delete the car.')
    } finally {
      setDeletingId(null)
    }
  }

  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-slate-900">Manage cars</h1>
          <p className="text-sm text-slate-500">Add, edit and remove cars from your fleet.</p>
        </div>
        <button onClick={openCreate} className="btn-primary">
          <Plus className="h-4 w-4" /> Add car
        </button>
      </div>

      {error && <div className="mt-4 rounded-lg bg-red-50 px-4 py-3 text-sm text-red-700 ring-1 ring-red-200">{error}</div>}
      {notice && <div className="mt-4 rounded-lg bg-emerald-50 px-4 py-3 text-sm text-emerald-700 ring-1 ring-emerald-200">{notice}</div>}

      <div className="card mt-6 overflow-hidden">
        {loading ? (
          <div className="space-y-2 p-5">
            {[0, 1, 2, 3].map((i) => <div key={i} className="h-14 animate-pulse rounded-lg bg-slate-100" />)}
          </div>
        ) : cars.length === 0 ? (
          <p className="p-10 text-center text-sm text-slate-500">No cars yet. Click “Add car” to create one.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-5 py-3">Car</th>
                  <th className="px-5 py-3">Reg. no.</th>
                  <th className="px-5 py-3">Price/hr</th>
                  <th className="px-5 py-3">Seats</th>
                  <th className="px-5 py-3">Status</th>
                  <th className="px-5 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {cars.map((car) => (
                  <tr key={car.id} className="hover:bg-slate-50">
                    <td className="px-5 py-3">
                      <div className="flex items-center gap-3">
                        <img
                          src={car.imageUrl || FALLBACK_CAR_IMAGE}
                          alt={car.carName}
                          className="h-10 w-14 rounded-lg object-cover ring-1 ring-slate-200"
                          onError={(e) => {
                            const img = e.currentTarget as HTMLImageElement
                            if (!img.dataset.fallbackApplied) {
                              img.dataset.fallbackApplied = 'true'
                              img.src = FALLBACK_CAR_IMAGE
                            }
                          }}
                        />
                        <div>
                          <p className="font-semibold text-slate-900">{car.brand} {car.carName}</p>
                          <p className="text-xs text-slate-400">
                            {car.model}{car.category ? ` · ${car.category}` : ''} · {car.fuelType} · {car.transmission}
                          </p>
                        </div>
                      </div>
                    </td>
                    <td className="px-5 py-3 text-slate-600">{car.registrationNumber}</td>
                    <td className="px-5 py-3 font-semibold text-slate-900">{inr(car.pricePerHour)}</td>
                    <td className="px-5 py-3 text-slate-600">{car.seatingCapacity}</td>
                    <td className="px-5 py-3">
                      <span className={`badge ${car.active ? 'bg-emerald-100 text-emerald-700' : 'bg-slate-200 text-slate-600'}`}>
                        {car.active ? 'Active' : 'Inactive'}
                      </span>
                    </td>
                    <td className="px-5 py-3">
                      <div className="flex justify-end gap-2">
                        <button onClick={() => openEdit(car)} className="btn-secondary px-2.5 py-1.5 text-xs">
                          <Pencil className="h-3.5 w-3.5" /> Edit
                        </button>
                        <button onClick={() => remove(car)} disabled={deletingId === car.id} className="btn-danger px-2.5 py-1.5 text-xs">
                          {deletingId === car.id ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Trash2 className="h-3.5 w-3.5" />} Delete
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {open && (
        <div className="fixed inset-0 z-50 flex items-start justify-center overflow-y-auto bg-slate-900/50 p-4 py-10">
          <div className="w-full max-w-2xl rounded-2xl bg-white shadow-2xl">
            <div className="flex items-center justify-between border-b border-slate-100 px-6 py-4">
              <h2 className="text-lg font-bold text-slate-900">{editing ? 'Edit car' : 'Add car'}</h2>
              <button onClick={() => setOpen(false)} className="rounded p-1 text-slate-500 hover:bg-slate-100" aria-label="Close">
                <X className="h-5 w-5" />
              </button>
            </div>

            <form onSubmit={save} className="space-y-4 p-6">
              <div className="grid gap-4 sm:grid-cols-2">
                <div>
                  <label className="label">Car name</label>
                  <input required value={form.carName} onChange={(e) => set('carName', e.target.value)} className="input" placeholder="Swift VXI" />
                </div>
                <div>
                  <label className="label">Brand</label>
                  <input required value={form.brand} onChange={(e) => set('brand', e.target.value)} className="input" placeholder="Maruti Suzuki" />
                </div>
                <div>
                  <label className="label">Model</label>
                  <input required value={form.model} onChange={(e) => set('model', e.target.value)} className="input" placeholder="Swift VXI" />
                </div>
                <div>
                  <label className="label">Registration number</label>
                  <input required value={form.registrationNumber} onChange={(e) => set('registrationNumber', e.target.value)} className="input" placeholder="KA01AB1234" />
                </div>
                <div>
                  <label className="label">Category</label>
                  <select value={form.category ?? 'Hatchback'} onChange={(e) => set('category', e.target.value)} className="input">
                    {CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
                  </select>
                </div>
                <div>
                  <label className="label">Manufacturing year</label>
                  <input type="number" min={1990} max={2030} value={form.manufacturingYear ?? ''} onChange={(e) => set('manufacturingYear', e.target.value ? Number(e.target.value) : '')} className="input" placeholder="2023" />
                </div>
                <div>
                  <label className="label">Price per hour (₹)</label>
                  <input required type="number" min={1} step={1} value={form.pricePerHour} onChange={(e) => set('pricePerHour', Number(e.target.value))} className="input" />
                </div>
                <div>
                  <label className="label">Seating capacity</label>
                  <input required type="number" min={1} max={60} value={form.seatingCapacity} onChange={(e) => set('seatingCapacity', Number(e.target.value))} className="input" />
                </div>
                <div>
                  <label className="label">Fuel type</label>
                  <select value={form.fuelType} onChange={(e) => set('fuelType', e.target.value)} className="input">
                    {['Petrol', 'Diesel', 'Electric', 'CNG', 'Hybrid'].map((f) => <option key={f} value={f}>{f}</option>)}
                  </select>
                </div>
                <div>
                  <label className="label">Transmission</label>
                  <select value={form.transmission} onChange={(e) => set('transmission', e.target.value)} className="input">
                    {['Manual', 'Automatic'].map((t) => <option key={t} value={t}>{t}</option>)}
                  </select>
                </div>
                <div>
                  <label className="label">Mileage (optional)</label>
                  <input value={form.mileage ?? ''} onChange={(e) => set('mileage', e.target.value)} className="input" placeholder="e.g. 22.3 km/l" />
                </div>
                <div>
                  <label className="label">Image URL</label>
                  <input value={form.imageUrl} onChange={(e) => set('imageUrl', e.target.value)} className="input" placeholder="/images/cars/..." />
                </div>
              </div>

              <div>
                <label className="label">Description</label>
                <textarea required rows={3} value={form.description} onChange={(e) => set('description', e.target.value)} className="input" placeholder="Tell customers about this car…" />
              </div>

              <label className="flex items-center gap-2 text-sm text-slate-700">
                <input type="checkbox" checked={form.active} onChange={(e) => set('active', e.target.checked)} className="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500" />
                Active (bookable)
              </label>

              {formError && <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 ring-1 ring-red-200">{formError}</p>}

              <div className="flex justify-end gap-3 border-t border-slate-100 pt-4">
                <button type="button" onClick={() => setOpen(false)} className="btn-secondary">Cancel</button>
                <button type="submit" disabled={saving} className="btn-primary">
                  {saving && <Loader2 className="h-4 w-4 animate-spin" />}
                  {editing ? 'Save changes' : 'Add car'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
