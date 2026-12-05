import { useMemo, useState } from 'react'
import { ChevronLeft, ChevronRight } from 'lucide-react'
import type { BookedSlot } from '../types'

interface BookingCalendarProps {
  bookedSlots: BookedSlot[]
  selectedDate: string
  onSelectDate: (date: string) => void
}

const BUSINESS_START_HOUR = 8
const BUSINESS_END_HOUR = 22
const BUSINESS_MINUTES = (BUSINESS_END_HOUR - BUSINESS_START_HOUR) * 60

function isoDate(d: Date): string {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

function startOfDay(d: Date): Date {
  return new Date(d.getFullYear(), d.getMonth(), d.getDate())
}

type DayState = 'free' | 'partial' | 'full' | 'past' | 'outside'

function dayState(date: Date, bookedSlots: BookedSlot[], today: Date): DayState {
  const dayStart = startOfDay(date)
  if (dayStart < today) return 'past'

  const bizStart = new Date(date.getFullYear(), date.getMonth(), date.getDate(), BUSINESS_START_HOUR)
  const bizEnd = new Date(date.getFullYear(), date.getMonth(), date.getDate(), BUSINESS_END_HOUR)

  let covered = 0
  for (const slot of bookedSlots) {
    const s = new Date(slot.start)
    const e = new Date(slot.end)
    if (Number.isNaN(s.getTime()) || Number.isNaN(e.getTime())) continue
    const from = Math.max(s.getTime(), bizStart.getTime())
    const to = Math.min(e.getTime(), bizEnd.getTime())
    if (to > from) covered += (to - from) / 60000
  }

  const free = Math.max(0, BUSINESS_MINUTES - covered)
  if (free < 60) return 'full'
  if (covered > 0) return 'partial'
  return 'free'
}

const stateClasses: Record<DayState, string> = {
  free: 'bg-emerald-50 text-emerald-800 ring-1 ring-emerald-200 hover:bg-emerald-100',
  partial: 'bg-amber-50 text-amber-800 ring-1 ring-amber-200 hover:bg-amber-100',
  full: 'bg-red-50 text-red-700 ring-1 ring-red-200 cursor-not-allowed',
  past: 'bg-slate-50 text-slate-300 cursor-not-allowed',
  outside: 'invisible',
}

export default function BookingCalendar({ bookedSlots, selectedDate, onSelectDate }: BookingCalendarProps) {
  const today = useMemo(() => startOfDay(new Date()), [])
  const initial = selectedDate ? new Date(`${selectedDate}T00:00:00`) : new Date()
  const [view, setView] = useState(new Date(initial.getFullYear(), initial.getMonth(), 1))

  const firstOfMonth = new Date(view.getFullYear(), view.getMonth(), 1)
  const daysInMonth = new Date(view.getFullYear(), view.getMonth() + 1, 0).getDate()
  const leadingBlanks = firstOfMonth.getDay()

  const cells: { date: Date | null; key: string }[] = []
  for (let i = 0; i < leadingBlanks; i += 1) cells.push({ date: null, key: `b${i}` })
  for (let d = 1; d <= daysInMonth; d += 1) {
    cells.push({ date: new Date(view.getFullYear(), view.getMonth(), d), key: `d${d}` })
  }

  const monthLabel = view.toLocaleDateString('en-IN', { month: 'long', year: 'numeric' })
  const weekdays = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']

  return (
    <div className="rounded-xl border border-slate-200 bg-white p-4">
      <div className="mb-3 flex items-center justify-between">
        <button
          type="button"
          onClick={() => setView(new Date(view.getFullYear(), view.getMonth() - 1, 1))}
          className="rounded-lg p-1.5 text-slate-600 hover:bg-slate-100"
          aria-label="Previous month"
        >
          <ChevronLeft className="h-5 w-5" />
        </button>
        <p className="text-sm font-semibold text-slate-800">{monthLabel}</p>
        <button
          type="button"
          onClick={() => setView(new Date(view.getFullYear(), view.getMonth() + 1, 1))}
          className="rounded-lg p-1.5 text-slate-600 hover:bg-slate-100"
          aria-label="Next month"
        >
          <ChevronRight className="h-5 w-5" />
        </button>
      </div>

      <div className="grid grid-cols-7 gap-1 text-center text-[11px] font-semibold uppercase text-slate-400">
        {weekdays.map((w) => (
          <div key={w} className="py-1">{w}</div>
        ))}
      </div>

      <div className="mt-1 grid grid-cols-7 gap-1">
        {cells.map(({ date, key }) => {
          if (!date) return <div key={key} className={stateClasses.outside} />
          const iso = isoDate(date)
          const state = dayState(date, bookedSlots, today)
          const disabled = state === 'past' || state === 'full'
          const selected = iso === selectedDate
          return (
            <button
              key={key}
              type="button"
              disabled={disabled}
              onClick={() => onSelectDate(iso)}
              className={`flex h-9 items-center justify-center rounded-lg text-sm font-medium transition ${
                selected
                  ? 'bg-brand-600 text-white ring-2 ring-brand-300'
                  : stateClasses[state]
              }`}
              title={
                state === 'free'
                  ? 'Available all day'
                  : state === 'partial'
                    ? 'Partially booked'
                    : state === 'full'
                      ? 'Fully booked'
                      : 'Past date'
              }
            >
              {date.getDate()}
            </button>
          )
        })}
      </div>

      <div className="mt-3 flex flex-wrap gap-x-4 gap-y-1 text-[11px] text-slate-500">
        <span className="inline-flex items-center gap-1"><span className="h-2.5 w-2.5 rounded-full bg-emerald-400" /> Available</span>
        <span className="inline-flex items-center gap-1"><span className="h-2.5 w-2.5 rounded-full bg-amber-400" /> Partially booked</span>
        <span className="inline-flex items-center gap-1"><span className="h-2.5 w-2.5 rounded-full bg-red-400" /> Fully booked</span>
        <span className="inline-flex items-center gap-1"><span className="h-2.5 w-2.5 rounded-full bg-slate-300" /> Past</span>
      </div>
    </div>
  )
}
