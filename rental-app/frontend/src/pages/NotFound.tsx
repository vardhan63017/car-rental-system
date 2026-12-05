import { Link } from 'react-router-dom'
import { Car } from 'lucide-react'

export default function NotFound() {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-slate-50 px-4 text-center">
      <span className="flex h-14 w-14 items-center justify-center rounded-2xl bg-brand-600 text-white">
        <Car className="h-7 w-7" />
      </span>
      <h1 className="mt-6 text-5xl font-extrabold text-slate-900">404</h1>
      <p className="mt-2 text-lg font-semibold text-slate-700">This road leads nowhere</p>
      <p className="mt-1 text-sm text-slate-500">The page you are looking for does not exist or has moved.</p>
      <div className="mt-6 flex gap-3">
        <Link to="/" className="btn-primary">Go home</Link>
        <Link to="/cars" className="btn-secondary">Browse cars</Link>
      </div>
    </div>
  )
}
