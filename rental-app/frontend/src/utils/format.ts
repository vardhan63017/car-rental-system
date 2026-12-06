export const FALLBACK_CAR_IMAGE = '/images/cars/fallback-car.svg'

export function inr(value: number | null | undefined): string {
  if (value === null || value === undefined) return '₹0'
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 0,
  }).format(value)
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value) return '—'
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return value
  return d.toLocaleString('en-IN', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
}

export function formatDate(value: string | null | undefined): string {
  if (!value) return '—'
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return value
  return d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' })
}

export function statusClasses(status: string): string {
  switch (status) {
    case 'PENDING':
      return 'bg-amber-100 text-amber-800'
    case 'CONFIRMED':
      return 'bg-brand-100 text-brand-800'
    case 'COMPLETED':
      return 'bg-emerald-100 text-emerald-800'
    case 'CANCELLED':
      return 'bg-slate-200 text-slate-700'
    case 'REJECTED':
      return 'bg-red-100 text-red-700'
    default:
      return 'bg-slate-100 text-slate-700'
  }
}

export function paymentStatusClasses(status?: string | null): string {
  switch (status) {
    case 'SUCCESS':
      return 'bg-emerald-100 text-emerald-800'
    case 'PENDING':
      return 'bg-amber-100 text-amber-800'
    case 'EXPIRED':
      return 'bg-orange-100 text-orange-800'
    case 'FAILED':
      return 'bg-red-100 text-red-700'
    case 'CANCELLED':
      return 'bg-slate-200 text-slate-700'
    default:
      return 'bg-slate-100 text-slate-600'
  }
}
