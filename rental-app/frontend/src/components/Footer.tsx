import { Link } from 'react-router-dom'
import { Car, Mail, MapPin, Phone } from 'lucide-react'

export default function Footer() {
  return (
    <footer className="mt-16 border-t border-slate-200 bg-white">
      <div className="mx-auto grid max-w-7xl gap-10 px-4 py-12 sm:px-6 md:grid-cols-4">
        <div className="md:col-span-2">
          <Link to="/" className="flex items-center gap-2">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-brand-600 text-white">
              <Car className="h-5 w-5" />
            </span>
            <span className="text-xl font-extrabold tracking-tight text-slate-900">RENTALY</span>
          </Link>
          <p className="mt-4 max-w-md text-sm leading-relaxed text-slate-600">
            Affordable, convenient and reliable car rentals by the hour. Your Journey, Your Car,
            Your Way.
          </p>
          <ul className="mt-5 space-y-2 text-sm text-slate-600">
            <li className="flex items-center gap-2">
              <Mail className="h-4 w-4 text-brand-600" /> support@rentaly.example
            </li>
            <li className="flex items-center gap-2">
              <Phone className="h-4 w-4 text-brand-600" /> +91 90000 00000
            </li>
            <li className="flex items-center gap-2">
              <MapPin className="h-4 w-4 text-brand-600" /> Bengaluru, India
            </li>
          </ul>
        </div>

        <div>
          <h4 className="text-sm font-semibold uppercase tracking-wide text-slate-900">Explore</h4>
          <ul className="mt-4 space-y-2 text-sm text-slate-600">
            <li><Link to="/" className="hover:text-brand-700">Home</Link></li>
            <li><Link to="/cars" className="hover:text-brand-700">Browse Cars</Link></li>
            <li><Link to="/#how-it-works" className="hover:text-brand-700">How It Works</Link></li>
            <li><Link to="/#about" className="hover:text-brand-700">About Us</Link></li>
          </ul>
        </div>

        <div>
          <h4 className="text-sm font-semibold uppercase tracking-wide text-slate-900">Account</h4>
          <ul className="mt-4 space-y-2 text-sm text-slate-600">
            <li><Link to="/login" className="hover:text-brand-700">Login</Link></li>
            <li><Link to="/register" className="hover:text-brand-700">Register</Link></li>
            <li><Link to="/terms" className="hover:text-brand-700">Terms &amp; Conditions</Link></li>
            <li><Link to="/privacy" className="hover:text-brand-700">Privacy Policy</Link></li>
          </ul>
        </div>
      </div>
      <div className="border-t border-slate-100 py-5 text-center text-xs text-slate-500">
        © {new Date().getFullYear()} Rentaly. All rights reserved.
      </div>
    </footer>
  )
}
