import { useEffect, useState } from 'react'
import { ChevronLeft, ChevronRight, ExternalLink, Image as ImageIcon } from 'lucide-react'
import type { CarImage } from '../types'
import { FALLBACK_CAR_IMAGE } from '../utils/format'

interface VehicleGalleryProps {
  images: CarImage[]
  carTitle: string
  fallbackImageUrl?: string
}

export default function VehicleGallery({ images, carTitle, fallbackImageUrl }: VehicleGalleryProps) {
  const effectiveImages: CarImage[] =
    images.length > 0
      ? images
      : [
          {
            id: 0,
            carId: 0,
            vehicleName: carTitle,
            imageUrl: fallbackImageUrl || FALLBACK_CAR_IMAGE,
            viewType: 'Primary',
            description: carTitle,
            displayOrder: 0,
          },
        ]

  const [selectedIndex, setSelectedIndex] = useState(0)

  useEffect(() => {
    setSelectedIndex(0)
  }, [carTitle, images.length])

  const current = effectiveImages[Math.min(selectedIndex, effectiveImages.length - 1)]
  const hasMultiple = effectiveImages.length > 1

  const prev = () =>
    setSelectedIndex((idx) => (idx - 1 + effectiveImages.length) % effectiveImages.length)
  const next = () =>
    setSelectedIndex((idx) => (idx + 1) % effectiveImages.length)

  return (
    <div>
      <div className="relative overflow-hidden rounded-2xl bg-slate-100 ring-1 ring-slate-200">
        <img
          key={current.imageUrl}
          src={current.imageUrl || FALLBACK_CAR_IMAGE}
          alt={current.description || `${carTitle} - ${current.viewType}`}
          className="h-72 w-full object-cover sm:h-96"
          onError={(e) => {
            const img = e.currentTarget as HTMLImageElement
            if (!img.dataset.fallbackApplied) {
              img.dataset.fallbackApplied = 'true'
              img.src = FALLBACK_CAR_IMAGE
            }
          }}
        />

        <div className="absolute left-3 top-3 flex items-center gap-2">
          <span className="badge bg-slate-900/75 text-white backdrop-blur">
            <ImageIcon className="mr-1 h-3 w-3" />
            {current.viewType} View
          </span>
          {hasMultiple && (
            <span className="badge bg-white/90 text-slate-700 backdrop-blur">
              {selectedIndex + 1} / {effectiveImages.length}
            </span>
          )}
        </div>

        {hasMultiple && (
          <>
            <button
              type="button"
              onClick={prev}
              aria-label="Previous vehicle photo"
              className="absolute left-3 top-1/2 flex h-9 w-9 -translate-y-1/2 items-center justify-center rounded-full bg-white/90 text-slate-800 shadow-md transition hover:bg-white"
            >
              <ChevronLeft className="h-5 w-5" />
            </button>
            <button
              type="button"
              onClick={next}
              aria-label="Next vehicle photo"
              className="absolute right-3 top-1/2 flex h-9 w-9 -translate-y-1/2 items-center justify-center rounded-full bg-white/90 text-slate-800 shadow-md transition hover:bg-white"
            >
              <ChevronRight className="h-5 w-5" />
            </button>
          </>
        )}
      </div>

      {hasMultiple && (
        <div className="mt-3 grid grid-cols-4 gap-2.5 sm:gap-3">
          {effectiveImages.map((img, i) => {
            const active = i === selectedIndex
            return (
              <button
                key={`${img.id}-${img.imageUrl}-${i}`}
                type="button"
                onClick={() => setSelectedIndex(i)}
                className={`group relative overflow-hidden rounded-xl bg-slate-100 text-left transition ${
                  active
                    ? 'ring-2 ring-brand-600 ring-offset-2'
                    : 'ring-1 ring-slate-200 hover:ring-brand-300'
                }`}
                aria-label={`Show ${img.viewType} view`}
              >
                <img
                  src={img.imageUrl || FALLBACK_CAR_IMAGE}
                  alt={`${carTitle} ${img.viewType}`}
                  className="h-16 w-full object-cover sm:h-20"
                  onError={(e) => {
                    const el = e.currentTarget as HTMLImageElement
                    if (!el.dataset.fallbackApplied) {
                      el.dataset.fallbackApplied = 'true'
                      el.src = FALLBACK_CAR_IMAGE
                    }
                  }}
                />
                <span className="absolute inset-x-0 bottom-0 bg-gradient-to-t from-slate-900/70 to-transparent px-2 py-1 text-[11px] font-medium text-white">
                  {img.viewType}
                </span>
              </button>
            )
          })}
        </div>
      )}

      {(current.attribution || current.sourceWebsite) && (
        <div className="mt-2 flex flex-wrap items-center justify-between gap-2 text-xs text-slate-500">
          <span>
            {current.description ? `${current.description} · ` : ''}
            {current.attribution ? `Photo: ${current.attribution}` : ''}
          </span>
          {current.sourceUrl && (
            <a
              href={current.sourceUrl}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1 font-medium text-brand-700 hover:underline"
            >
              {current.sourceWebsite || 'Source'} <ExternalLink className="h-3 w-3" />
            </a>
          )}
        </div>
      )}
    </div>
  )
}
