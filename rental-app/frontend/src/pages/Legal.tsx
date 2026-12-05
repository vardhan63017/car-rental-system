import { Link } from 'react-router-dom'
import { ArrowLeft } from 'lucide-react'

export default function Legal({ kind }: { kind: 'terms' | 'privacy' }) {
  const isTerms = kind === 'terms'
  return (
    <div className="mx-auto max-w-3xl px-4 py-14 sm:px-6">
      <Link to="/" className="inline-flex items-center gap-1 text-sm font-medium text-slate-500 hover:text-brand-700">
        <ArrowLeft className="h-4 w-4" /> Back home
      </Link>
      <h1 className="mt-4 text-3xl font-extrabold tracking-tight text-slate-900">
        {isTerms ? 'Terms & Conditions' : 'Privacy Policy'}
      </h1>
      <p className="mt-2 text-sm text-slate-500">Last updated: {new Date().getFullYear()}</p>

      <div className="prose-rentaly mt-8 space-y-6 text-sm leading-relaxed text-slate-600">
        {isTerms ? (
          <>
            <section>
              <h2 className="text-lg font-bold text-slate-900">1. Rentals</h2>
              <p>Rentaly provides cars for hire on an hourly basis. A booking is confirmed only after an administrator approves the request. Prices are shown per hour and the total is calculated using the booked duration, rounded up to the next whole hour with a minimum of one hour.</p>
            </section>
            <section>
              <h2 className="text-lg font-bold text-slate-900">2. Eligibility</h2>
              <p>You must hold a valid driving licence and be legally permitted to drive the vehicle you rent. You are responsible for the vehicle during the rental period.</p>
            </section>
            <section>
              <h2 className="text-lg font-bold text-slate-900">3. Cancellations</h2>
              <p>You may cancel a pending or confirmed booking from your dashboard before the rental begins. Cancelled bookings release the reserved time slot for other customers.</p>
            </section>
            <section>
              <h2 className="text-lg font-bold text-slate-900">4. Liability</h2>
              <p>This is a demonstration project. Rentaly is not a real rental operator and assumes no liability for actual vehicle use.</p>
            </section>
          </>
        ) : (
          <>
            <section>
              <h2 className="text-lg font-bold text-slate-900">1. Information we collect</h2>
              <p>We store the name, email and phone number you provide when registering, together with your bookings. Passwords are stored using a one-way hash and are never readable by us.</p>
            </section>
            <section>
              <h2 className="text-lg font-bold text-slate-900">2. How we use it</h2>
              <p>Your information is used solely to operate your account and manage bookings. We do not sell your data to third parties.</p>
            </section>
            <section>
              <h2 className="text-lg font-bold text-slate-900">3. Security</h2>
              <p>Sessions are protected with HTTP-only cookies and CSRF protection. Access to admin data is restricted to administrators.</p>
            </section>
            <section>
              <h2 className="text-lg font-bold text-slate-900">4. Contact</h2>
              <p>Questions about your data can be sent to support@rentaly.example.</p>
            </section>
          </>
        )}
      </div>
    </div>
  )
}
