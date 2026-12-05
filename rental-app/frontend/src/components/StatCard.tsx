import { Link } from 'react-router-dom'
import type { LucideIcon } from 'lucide-react'

interface StatCardProps {
  label: string
  value: number | string
  icon: LucideIcon
  to: string
  tone?: 'brand' | 'amber' | 'emerald' | 'slate' | 'red'
}

const tones: Record<string, string> = {
  brand: 'bg-brand-50 text-brand-700 ring-brand-100',
  amber: 'bg-amber-50 text-amber-700 ring-amber-100',
  emerald: 'bg-emerald-50 text-emerald-700 ring-emerald-100',
  slate: 'bg-slate-50 text-slate-700 ring-slate-200',
  red: 'bg-red-50 text-red-700 ring-red-100',
}

export default function StatCard({ label, value, icon: Icon, to, tone = 'brand' }: StatCardProps) {
  return (
    <Link
      to={to}
      className="group card flex items-center gap-4 p-5 transition hover:-translate-y-0.5 hover:shadow-md"
    >
      <span className={`flex h-12 w-12 items-center justify-center rounded-xl ring-1 ${tones[tone]}`}>
        <Icon className="h-6 w-6" />
      </span>
      <span className="min-w-0">
        <span className="block truncate text-sm font-medium text-slate-500">{label}</span>
        <span className="block text-2xl font-bold text-slate-900">{value}</span>
      </span>
    </Link>
  )
}
