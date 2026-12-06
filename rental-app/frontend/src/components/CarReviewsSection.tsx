import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertCircle,
  CheckCircle2,
  FlaskConical,
  Loader2,
  MessageSquarePlus,
  ShieldCheck,
  Smile,
  Star,
  ThumbsUp,
} from 'lucide-react'
import { apiGet, apiPost, apiPostJson } from '../api/client'
import type { CarReviewsResponse, Review } from '../types'
import { formatDate } from '../utils/format'

interface CarReviewsSectionProps {
  carId: number
  carTitle: string
  isAuthenticated: boolean
  onReviewsUpdated?: () => void
}

type SortOption = 'relevant' | 'recent' | 'highest' | 'lowest'

const SORT_LABELS: { value: SortOption; label: string }[] = [
  { value: 'relevant', label: 'Most Relevant' },
  { value: 'recent', label: 'Most Recent' },
  { value: 'highest', label: 'Highest Rating' },
  { value: 'lowest', label: 'Lowest Rating' },
]

export default function CarReviewsSection({
  carId,
  carTitle,
  isAuthenticated,
  onReviewsUpdated,
}: CarReviewsSectionProps) {
  const [data, setData] = useState<CarReviewsResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [sort, setSort] = useState<SortOption>('relevant')
  const [starFilter, setStarFilter] = useState<number | null>(null)

  // Review submission state
  const [rating, setRating] = useState(5)
  const [title, setTitle] = useState('')
  const [comment, setComment] = useState('')
  const [prosTags, setProsTags] = useState('')
  const [consTags, setConsTags] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [submitError, setSubmitError] = useState('')
  const [submitSuccess, setSubmitSuccess] = useState('')

  // Helpful button state
  const [helpfulBusyId, setHelpfulBusyId] = useState<number | null>(null)
  const [votedIds, setVotedIds] = useState<Record<number, boolean>>({})
  const [actionNotice, setActionNotice] = useState('')

  const loadReviews = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const qs = new URLSearchParams({ sort })
      if (starFilter !== null) qs.set('rating', String(starFilter))
      const res = await apiGet<CarReviewsResponse>(`/api/cars/${carId}/reviews?${qs.toString()}`)
      setData(res)
    } catch (err) {
      setError((err as Error).message || 'Could not load reviews.')
    } finally {
      setLoading(false)
    }
  }, [carId, sort, starFilter])

  useEffect(() => {
    loadReviews()
  }, [loadReviews])

  const submitReview = async (e: React.FormEvent) => {
    e.preventDefault()
    setSubmitError('')
    setSubmitSuccess('')
    if (!title.trim() || comment.trim().length < 10) {
      setSubmitError('Please provide a review title and at least 10 characters of feedback.')
      return
    }
    setSubmitting(true)
    try {
      await apiPostJson(`/api/cars/${carId}/reviews`, {
        rating,
        title: title.trim(),
        comment: comment.trim(),
        bookingId: data?.eligibility.eligibleBookingId ?? undefined,
        prosTags: prosTags.trim() || undefined,
        consTags: consTags.trim() || undefined,
      })
      setTitle('')
      setComment('')
      setProsTags('')
      setConsTags('')
      setRating(5)
      setSubmitSuccess('Thank you! Your verified review has been saved and ratings updated.')
      await loadReviews()
      onReviewsUpdated?.()
    } catch (err) {
      setSubmitError((err as Error).message || 'Could not submit your review.')
    } finally {
      setSubmitting(false)
    }
  }

  const markHelpful = async (review: Review) => {
    if (!isAuthenticated) {
      setActionNotice('Please log in as a customer to mark reviews as helpful.')
      return
    }
    if (votedIds[review.id]) return
    setHelpfulBusyId(review.id)
    setActionNotice('')
    try {
      const updated = await apiPost<Review>(`/api/reviews/${review.id}/helpful`)
      setVotedIds((prev) => ({ ...prev, [review.id]: true }))
      setData((prev) =>
        prev
          ? {
              ...prev,
              reviews: prev.reviews.map((r) => (r.id === updated.id ? updated : r)),
            }
          : prev,
      )
    } catch (err) {
      setActionNotice((err as Error).message || 'Could not record helpful vote.')
    } finally {
      setHelpfulBusyId(null)
    }
  }

  if (loading && !data) {
    return (
      <section className="mt-10 card p-6">
        <div className="h-44 animate-pulse rounded-xl bg-slate-100" />
      </section>
    )
  }

  if (error && !data) {
    return (
      <section className="mt-10 card p-6 text-sm text-red-700">
        {error}
      </section>
    )
  }

  if (!data) return null

  const { summary, reviews, eligibility } = data

  return (
    <section id="reviews" className="mt-12 space-y-6">
      {/* Customer Satisfaction & Flipkart-style Rating Summary */}
      <div className="card p-6">
        <div className="flex flex-wrap items-start justify-between gap-4 border-b border-slate-100 pb-4">
          <div>
            <h2 className="text-2xl font-extrabold tracking-tight text-slate-900">
              Ratings, Satisfaction &amp; Reviews
            </h2>
            <p className="mt-1 text-sm text-slate-500">
              Feedback overview for {carTitle}
            </p>
          </div>
          {summary.demoReviewsCount > 0 && (
            <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-50 px-3 py-1 text-xs font-semibold text-amber-800 ring-1 ring-amber-200">
              <FlaskConical className="h-3.5 w-3.5" />
              {summary.realReviewsCount > 0
                ? `${summary.realReviewsCount} verified + ${summary.demoReviewsCount} demo sample reviews`
                : `Includes ${summary.demoReviewsCount} clearly labelled demo sample reviews`}
            </span>
          )}
        </div>

        <div className="mt-6 grid gap-8 lg:grid-cols-[260px_1fr_1fr]">
          {/* Overall Score */}
          <div className="flex flex-col items-center justify-center rounded-2xl bg-slate-50 p-5 text-center ring-1 ring-slate-200/70">
            <div className="flex items-baseline gap-1">
              <span className="text-4xl font-extrabold text-slate-900">
                {summary.totalReviews > 0 ? summary.averageRating.toFixed(1) : '—'}
              </span>
              <span className="text-lg font-semibold text-slate-400">/ 5</span>
            </div>
            <div className="mt-2 flex items-center gap-1">
              {[1, 2, 3, 4, 5].map((s) => (
                <Star
                  key={s}
                  className={`h-4 w-4 ${
                    s <= Math.round(summary.averageRating)
                      ? 'fill-amber-400 text-amber-400'
                      : 'text-slate-300'
                  }`}
                />
              ))}
            </div>
            <p className="mt-2 text-sm font-medium text-slate-600">
              {summary.totalReviews} {summary.totalReviews === 1 ? 'Review' : 'Reviews'}
            </p>
            <div className="mt-3 inline-flex items-center gap-1.5 rounded-full bg-emerald-100 px-3 py-1 text-xs font-bold text-emerald-800">
              <Smile className="h-3.5 w-3.5" />
              {summary.satisfactionPercentage}% Customer Satisfaction
            </div>
          </div>

          {/* Flipkart-style 5->1 Rating Distribution Bars */}
          <div className="space-y-2.5 self-center">
            {summary.distribution.map((bucket) => {
              const isActive = starFilter === bucket.stars
              const barColor =
                bucket.stars >= 4
                  ? 'bg-emerald-500'
                  : bucket.stars === 3
                    ? 'bg-amber-400'
                    : 'bg-red-500'
              return (
                <button
                  key={bucket.stars}
                  type="button"
                  onClick={() => setStarFilter(isActive ? null : bucket.stars)}
                  className={`flex w-full items-center gap-3 rounded-lg px-2 py-1 text-left text-sm transition ${
                    isActive ? 'bg-brand-50 ring-1 ring-brand-200' : 'hover:bg-slate-50'
                  }`}
                  title={`Filter by ${bucket.stars}-star reviews`}
                >
                  <span className="inline-flex w-12 shrink-0 items-center gap-1 font-semibold text-slate-700">
                    {bucket.stars} <Star className="h-3.5 w-3.5 fill-slate-700 text-slate-700" />
                  </span>
                  <div className="h-2.5 flex-1 overflow-hidden rounded-full bg-slate-200">
                    <div
                      className={`h-full rounded-full transition-all duration-300 ${barColor}`}
                      style={{ width: `${bucket.percentage}%` }}
                    />
                  </div>
                  <span className="w-20 shrink-0 text-right text-xs font-medium text-slate-500">
                    {bucket.percentage}% ({bucket.count})
                  </span>
                </button>
              )
            })}
          </div>

          {/* Customer Highlights & Drawbacks derived from stored review records */}
          <div className="space-y-4 rounded-2xl bg-slate-50 p-5 ring-1 ring-slate-200/70">
            <div>
              <p className="text-xs font-bold uppercase tracking-wide text-emerald-700">
                Customer Highlights
              </p>
              {summary.highlights.length > 0 ? (
                <ul className="mt-2 flex flex-wrap gap-1.5">
                  {summary.highlights.map((h) => (
                    <li
                      key={h}
                      className="inline-flex items-center gap-1 rounded-full bg-emerald-100/80 px-2.5 py-1 text-xs font-medium text-emerald-900"
                    >
                      <CheckCircle2 className="h-3 w-3 text-emerald-700" />
                      {h}
                    </li>
                  ))}
                </ul>
              ) : (
                <p className="mt-1 text-xs text-slate-500">No feature highlights recorded yet.</p>
              )}
            </div>

            {summary.drawbacks.length > 0 && (
              <div>
                <p className="text-xs font-bold uppercase tracking-wide text-amber-700">
                  Commonly Reported Notes
                </p>
                <ul className="mt-2 flex flex-wrap gap-1.5">
                  {summary.drawbacks.map((d) => (
                    <li
                      key={d}
                      className="inline-flex items-center gap-1 rounded-full bg-amber-100/80 px-2.5 py-1 text-xs font-medium text-amber-900"
                    >
                      <AlertCircle className="h-3 w-3 text-amber-700" />
                      {d}
                    </li>
                  ))}
                </ul>
              </div>
            )}

            {summary.demoReviewsCount > 0 && summary.realReviewsCount === 0 && (
              <p className="border-t border-slate-200 pt-2 text-[11px] leading-relaxed text-slate-500">
                Note: Metrics above are calculated from seeded demo sample reviews until verified renters submit feedback.
              </p>
            )}
          </div>
        </div>
      </div>

      {/* Review Submission Box */}
      <div className="card p-6">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="flex items-center gap-2 text-lg font-bold text-slate-900">
            <MessageSquarePlus className="h-5 w-5 text-brand-600" />
            Write a Customer Review
          </h3>
          {eligibility.canReview && (
            <span className="badge bg-emerald-100 text-emerald-800">
              <ShieldCheck className="mr-1 h-3.5 w-3.5" />
              Verified Booking #{eligibility.eligibleBookingId}
            </span>
          )}
        </div>

        {eligibility.canReview ? (
          <form onSubmit={submitReview} className="mt-4 space-y-4">
            <div>
              <label className="label">Your Rating</label>
              <div className="flex items-center gap-1.5">
                {[1, 2, 3, 4, 5].map((s) => (
                  <button
                    key={s}
                    type="button"
                    onClick={() => setRating(s)}
                    className="rounded-lg p-1 transition hover:bg-slate-100"
                    aria-label={`Rate ${s} stars`}
                  >
                    <Star
                      className={`h-6 w-6 ${
                        s <= rating ? 'fill-amber-400 text-amber-400' : 'text-slate-300'
                      }`}
                    />
                  </button>
                ))}
                <span className="ml-2 text-sm font-semibold text-slate-700">{rating} / 5</span>
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="sm:col-span-2">
                <label className="label" htmlFor="reviewTitle">Review Title</label>
                <input
                  id="reviewTitle"
                  required
                  maxLength={150}
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="Summarize your driving experience…"
                  className="input"
                />
              </div>
              <div className="sm:col-span-2">
                <label className="label" htmlFor="reviewComment">Written Feedback</label>
                <textarea
                  id="reviewComment"
                  required
                  minLength={10}
                  maxLength={2000}
                  rows={3}
                  value={comment}
                  onChange={(e) => setComment(e.target.value)}
                  placeholder="Share comfort, cleanliness, driving feel, and pickup/return experience…"
                  className="input"
                />
              </div>
              <div>
                <label className="label" htmlFor="reviewPros">What you liked (optional, comma-separated)</label>
                <input
                  id="reviewPros"
                  maxLength={300}
                  value={prosTags}
                  onChange={(e) => setProsTags(e.target.value)}
                  placeholder="e.g. Good AC, Smooth drive"
                  className="input"
                />
              </div>
              <div>
                <label className="label" htmlFor="reviewCons">Any drawbacks (optional, comma-separated)</label>
                <input
                  id="reviewCons"
                  maxLength={300}
                  value={consTags}
                  onChange={(e) => setConsTags(e.target.value)}
                  placeholder="e.g. Small boot space"
                  className="input"
                />
              </div>
            </div>

            {submitError && (
              <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 ring-1 ring-red-200">{submitError}</p>
            )}
            {submitSuccess && (
              <p className="rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700 ring-1 ring-emerald-200">{submitSuccess}</p>
            )}

            <button type="submit" disabled={submitting} className="btn-primary">
              {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
              Submit Verified Review
            </button>
          </form>
        ) : (
          <div className="mt-3 flex flex-wrap items-center justify-between gap-3 rounded-xl bg-slate-50 px-4 py-3 text-sm text-slate-600 ring-1 ring-slate-200">
            <span>{eligibility.reason}</span>
            {!isAuthenticated && (
              <Link to="/login" className="btn-secondary py-1.5 text-xs">
                Log in to review
              </Link>
            )}
          </div>
        )}
      </div>

      {/* Filter & Sort Controls + Review List */}
      <div className="card p-6">
        <div className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-100 pb-4">
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => setStarFilter(null)}
              className={`rounded-full px-3 py-1 text-xs font-semibold transition ${
                starFilter === null
                  ? 'bg-brand-600 text-white'
                  : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
              }`}
            >
              All ({summary.totalReviews})
            </button>
            {[5, 4, 3, 2, 1].map((s) => (
              <button
                key={s}
                type="button"
                onClick={() => setStarFilter(starFilter === s ? null : s)}
                className={`inline-flex items-center gap-1 rounded-full px-3 py-1 text-xs font-semibold transition ${
                  starFilter === s
                    ? 'bg-brand-600 text-white'
                    : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
                }`}
              >
                {s} ★
              </button>
            ))}
          </div>

          <div className="flex items-center gap-2">
            <label htmlFor="reviewSort" className="text-xs font-semibold text-slate-500">
              Sort by:
            </label>
            <select
              id="reviewSort"
              value={sort}
              onChange={(e) => setSort(e.target.value as SortOption)}
              className="input w-auto py-1.5 text-xs"
            >
              {SORT_LABELS.map((opt) => (
                <option key={opt.value} value={opt.value}>{opt.label}</option>
              ))}
            </select>
          </div>
        </div>

        {actionNotice && (
          <p className="mt-3 rounded-lg bg-amber-50 px-3 py-2 text-xs text-amber-800 ring-1 ring-amber-200">
            {actionNotice}
          </p>
        )}

        {reviews.length === 0 ? (
          <div className="py-10 text-center text-sm text-slate-500">
            No reviews match the selected star filter.
          </div>
        ) : (
          <div className="mt-4 divide-y divide-slate-100">
            {reviews.map((review) => {
              const badgeColor =
                review.rating >= 4
                  ? 'bg-emerald-600 text-white'
                  : review.rating === 3
                    ? 'bg-amber-500 text-white'
                    : 'bg-red-600 text-white'
              return (
                <article key={review.id} className="py-5 first:pt-2 last:pb-1">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div className="flex items-center gap-3">
                      <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-brand-50 text-sm font-bold text-brand-700 ring-1 ring-brand-100">
                        {review.avatarInitials}
                      </span>
                      <div>
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-semibold text-slate-900">{review.reviewerName}</span>
                          {review.verifiedBooking ? (
                            <span className="badge bg-emerald-100 text-emerald-800">
                              <ShieldCheck className="mr-1 h-3 w-3" /> Verified Renter
                            </span>
                          ) : (
                            <span className="badge bg-amber-100 text-amber-800">
                              <FlaskConical className="mr-1 h-3 w-3" /> Demo Sample Review
                            </span>
                          )}
                        </div>
                        <p className="text-xs text-slate-500">
                          Reviewed {review.carModel} · {formatDate(review.createdAt)}
                        </p>
                      </div>
                    </div>

                    <span className={`inline-flex items-center gap-1 rounded-lg px-2.5 py-1 text-xs font-bold ${badgeColor}`}>
                      {review.rating} <Star className="h-3 w-3 fill-white" />
                    </span>
                  </div>

                  <h4 className="mt-3 font-bold text-slate-900">{review.title}</h4>
                  <p className="mt-1 text-sm leading-relaxed text-slate-600">{review.comment}</p>

                  {(review.pros.length > 0 || review.cons.length > 0) && (
                    <div className="mt-3 flex flex-wrap gap-1.5">
                      {review.pros.map((p) => (
                        <span key={p} className="rounded-md bg-emerald-50 px-2 py-0.5 text-xs font-medium text-emerald-700 ring-1 ring-emerald-200/70">
                          + {p}
                        </span>
                      ))}
                      {review.cons.map((c) => (
                        <span key={c} className="rounded-md bg-amber-50 px-2 py-0.5 text-xs font-medium text-amber-800 ring-1 ring-amber-200/70">
                          − {c}
                        </span>
                      ))}
                    </div>
                  )}

                  <div className="mt-3 flex items-center justify-between">
                    <button
                      type="button"
                      onClick={() => markHelpful(review)}
                      disabled={helpfulBusyId === review.id || votedIds[review.id]}
                      className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1 text-xs font-medium transition ${
                        votedIds[review.id]
                          ? 'bg-brand-50 text-brand-700 ring-1 ring-brand-200'
                          : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                      }`}
                    >
                      <ThumbsUp className="h-3.5 w-3.5" />
                      Helpful ({review.helpfulCount})
                    </button>
                  </div>
                </article>
              )
            })}
          </div>
        )}
      </div>
    </section>
  )
}
