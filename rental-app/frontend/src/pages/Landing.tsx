import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import {
  ArrowRight,
  CalendarCheck,
  Car as CarIcon,
  Clock,
  CreditCard,
  KeyRound,
  Search,
  ShieldCheck,
  Sparkles,
  Star,
  Users,
} from 'lucide-react'
import { apiGet } from '../api/client'
import type { Car } from '../types'
import CarCard from '../components/CarCard'
import { inr } from '../utils/format'

const HERO_IMAGE =
  'https://images.unsplash.com/photo-1494976388531-d1058494cdd8?auto=format&fit=crop&w=1200&q=80'

export default function Landing() {
  const [featured, setFeatured] = useState<Car[]>([])
  const [loading, setLoading] = useState(true)
  const [keyword, setKeyword] = useState('')
  const navigate = useNavigate()
  const location = useLocation()

  useEffect(() => {
    apiGet<Car[]>('/api/cars/available')
      .then((cars) => setFeatured(cars.slice(0, 3)))
      .catch(() => setFeatured([]))
      .finally(() => setLoading(false))
  }, [])

  useEffect(() => {
    if (location.hash) {
      const el = document.getElementById(location.hash.replace('#', ''))
      if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' })
    }
  }, [location.hash])

  const search = (e: React.FormEvent) => {
    e.preventDefault()
    const q = keyword.trim()
    navigate(q ? `/cars?keyword=${encodeURIComponent(q)}` : '/cars')
  }

  return (
    <div>
      {/* Hero */}
      <section className="relative overflow-hidden bg-gradient-to-br from-brand-700 via-brand-600 to-brand-800 text-white">
        <div className="pointer-events-none absolute -right-24 -top-24 h-96 w-96 rounded-full bg-white/10 blur-2xl" />
        <div className="pointer-events-none absolute -bottom-32 left-1/4 h-96 w-96 rounded-full bg-brand-400/20 blur-3xl" />
        <div className="mx-auto grid max-w-7xl items-center gap-12 px-4 py-16 sm:px-6 lg:grid-cols-2 lg:py-24">
          <div className="animate-slideUp">
            <span className="inline-flex items-center gap-2 rounded-full bg-white/15 px-3 py-1 text-xs font-semibold uppercase tracking-wide">
              <Sparkles className="h-3.5 w-3.5" /> Rent by the hour
            </span>
            <h1 className="mt-5 text-4xl font-extrabold leading-tight tracking-tight sm:text-5xl lg:text-6xl">
              Your Journey,<br />Your Car, Your Way
            </h1>
            <p className="mt-5 max-w-lg text-base leading-relaxed text-brand-100 sm:text-lg">
              Rent affordable cars for a few hours or a full day. Transparent hourly pricing,
              instant availability and a friendly assistant to guide you.
            </p>

            <form onSubmit={search} className="mt-8 flex max-w-lg gap-2 rounded-xl bg-white p-2 shadow-lg">
              <div className="flex flex-1 items-center gap-2 px-2">
                <Search className="h-5 w-5 shrink-0 text-slate-400" />
                <input
                  value={keyword}
                  onChange={(e) => setKeyword(e.target.value)}
                  placeholder="Search by brand, model or name…"
                  className="w-full bg-transparent text-sm text-slate-800 placeholder:text-slate-400 focus:outline-none"
                  aria-label="Search cars"
                />
              </div>
              <button type="submit" className="btn-primary shrink-0">
                Find Cars
              </button>
            </form>

            <div className="mt-8 flex flex-wrap items-center gap-x-8 gap-y-3 text-sm text-brand-100">
              <span className="inline-flex items-center gap-2"><ShieldCheck className="h-4 w-4" /> Verified cars</span>
              <span className="inline-flex items-center gap-2"><Clock className="h-4 w-4" /> Flexible hours</span>
              <span className="inline-flex items-center gap-2"><CreditCard className="h-4 w-4" /> Clear pricing</span>
            </div>
          </div>

          <div className="relative animate-fadeIn">
            <div className="overflow-hidden rounded-3xl shadow-2xl ring-1 ring-white/20">
              <img src={HERO_IMAGE} alt="Car ready for rent" className="h-72 w-full object-cover sm:h-96" />
            </div>
            <div className="absolute -bottom-6 left-4 rounded-2xl bg-white p-4 text-slate-900 shadow-xl sm:left-8">
              <p className="text-xs font-medium text-slate-500">Starting from</p>
              <p className="text-2xl font-extrabold text-brand-700">{inr(55)}<span className="text-sm font-semibold text-slate-500">/hr</span></p>
            </div>
            <div className="absolute -right-3 top-6 hidden items-center gap-2 rounded-2xl bg-white/95 px-4 py-3 text-slate-900 shadow-xl sm:flex">
              <Star className="h-5 w-5 fill-amber-400 text-amber-400" />
              <div>
                <p className="text-sm font-bold leading-none">4.8 / 5</p>
                <p className="text-[11px] text-slate-500">from happy renters</p>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Stats */}
      <section className="border-b border-slate-200 bg-white">
        <div className="mx-auto grid max-w-7xl grid-cols-2 gap-6 px-4 py-8 sm:px-6 md:grid-cols-4">
          {[
            { label: 'Cars available', value: '500+', icon: CarIcon },
            { label: 'Happy customers', value: '10,000+', icon: Users },
            { label: 'Average rating', value: '4.8 / 5', icon: Star },
            { label: 'Support', value: '24 / 7', icon: ShieldCheck },
          ].map((s) => (
            <div key={s.label} className="flex items-center gap-3">
              <span className="flex h-11 w-11 items-center justify-center rounded-xl bg-brand-50 text-brand-600">
                <s.icon className="h-5 w-5" />
              </span>
              <div>
                <p className="text-xl font-bold text-slate-900">{s.value}</p>
                <p className="text-xs text-slate-500">{s.label}</p>
              </div>
            </div>
          ))}
        </div>
      </section>

      {/* How it works */}
      <section id="how-it-works" className="scroll-mt-20 bg-slate-50 py-16">
        <div className="mx-auto max-w-7xl px-4 sm:px-6">
          <div className="mx-auto max-w-2xl text-center">
            <h2 className="text-3xl font-extrabold tracking-tight text-slate-900 sm:text-4xl">How it works</h2>
            <p className="mt-3 text-slate-600">Book a car in three simple steps — no paperwork, no waiting.</p>
          </div>

          <div className="mt-12 grid gap-6 md:grid-cols-3">
            {[
              { icon: Search, title: 'Choose your car', text: 'Browse verified cars with clear hourly prices and pick the one you like.' },
              { icon: CalendarCheck, title: 'Pick date & time', text: 'Select your pickup and return hours. We instantly check availability.' },
              { icon: KeyRound, title: 'Drive away', text: 'Confirm your booking and get ready to hit the road. It is that easy.' },
            ].map((step, i) => (
              <div key={step.title} className="card relative p-6">
                <span className="absolute right-5 top-5 text-4xl font-extrabold text-slate-100">{i + 1}</span>
                <span className="flex h-12 w-12 items-center justify-center rounded-xl bg-brand-600 text-white">
                  <step.icon className="h-6 w-6" />
                </span>
                <h3 className="mt-4 text-lg font-bold text-slate-900">{step.title}</h3>
                <p className="mt-2 text-sm leading-relaxed text-slate-600">{step.text}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Featured cars */}
      <section className="py-16">
        <div className="mx-auto max-w-7xl px-4 sm:px-6">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div>
              <h2 className="text-3xl font-extrabold tracking-tight text-slate-900 sm:text-4xl">Popular right now</h2>
              <p className="mt-2 text-slate-600">Affordable rides, ready when you are.</p>
            </div>
            <Link to="/cars" className="btn-secondary">
              View all cars <ArrowRight className="h-4 w-4" />
            </Link>
          </div>

          {loading ? (
            <div className="mt-8 grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
              {[0, 1, 2].map((i) => (
                <div key={i} className="card h-80 animate-pulse bg-slate-100" />
              ))}
            </div>
          ) : featured.length > 0 ? (
            <div className="mt-8 grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
              {featured.map((car) => (
                <CarCard key={car.id} car={car} />
              ))}
            </div>
          ) : (
            <p className="mt-8 rounded-xl bg-slate-100 p-6 text-center text-slate-500">
              No cars are listed yet. Please check back soon.
            </p>
          )}
        </div>
      </section>

      {/* Why choose us */}
      <section className="bg-white py-16">
        <div className="mx-auto max-w-7xl px-4 sm:px-6">
          <div className="grid gap-10 lg:grid-cols-2 lg:items-center">
            <div>
              <h2 className="text-3xl font-extrabold tracking-tight text-slate-900 sm:text-4xl">
                Why renters choose Rentaly
              </h2>
              <p className="mt-3 text-slate-600">
                We keep renting simple, transparent and affordable — whether you need a car for
                two hours or two days.
              </p>
              <div className="mt-8 grid gap-5 sm:grid-cols-2">
                {[
                  { icon: Clock, title: 'Hourly flexibility', text: 'Pay only for the hours you use.' },
                  { icon: ShieldCheck, title: 'Verified fleet', text: 'Every car is regularly checked.' },
                  { icon: CreditCard, title: 'No hidden fees', text: 'The price you see is the price you pay.' },
                  { icon: Users, title: 'For everyone', text: 'From city runs to weekend trips.' },
                ].map((f) => (
                  <div key={f.title} className="flex gap-3">
                    <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-brand-50 text-brand-600">
                      <f.icon className="h-5 w-5" />
                    </span>
                    <div>
                      <p className="font-semibold text-slate-900">{f.title}</p>
                      <p className="text-sm text-slate-600">{f.text}</p>
                    </div>
                  </div>
                ))}
              </div>
            </div>
            <div id="about" className="scroll-mt-20 card bg-slate-900 p-8 text-white">
              <h3 className="text-2xl font-bold">About Rentaly</h3>
              <p className="mt-4 text-sm leading-relaxed text-slate-300">
                Rentaly is a modern car rental platform built for people who value their time and
                money. Instead of rigid daily packages, we offer flexible hourly rentals so you
                only pay for what you need. Our fleet ranges from budget-friendly hatchbacks to
                premium sedans, all maintained to the highest standards.
              </p>
              <p className="mt-4 text-sm leading-relaxed text-slate-300">
                Book online, manage everything from your dashboard, and let our assistant answer
                your questions any time of day.
              </p>
              <Link to="/cars" className="btn-primary mt-6">
                Explore the fleet <ArrowRight className="h-4 w-4" />
              </Link>
            </div>
          </div>
        </div>
      </section>

      {/* CTA */}
      <section className="bg-brand-600 py-14 text-white">
        <div className="mx-auto flex max-w-5xl flex-col items-center justify-between gap-6 px-4 text-center sm:px-6 md:flex-row md:text-left">
          <div>
            <h2 className="text-2xl font-extrabold sm:text-3xl">Ready to hit the road?</h2>
            <p className="mt-2 text-brand-100">Create an account and book your first car in minutes.</p>
          </div>
          <div className="flex gap-3">
            <Link to="/register" className="btn bg-white text-brand-700 hover:bg-brand-50">Get started</Link>
            <Link to="/cars" className="btn bg-brand-700 text-white ring-1 ring-white/30 hover:bg-brand-800">
              Browse cars
            </Link>
          </div>
        </div>
      </section>
    </div>
  )
}
