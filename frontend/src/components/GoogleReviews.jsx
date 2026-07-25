import { useEffect, useRef, useState } from 'react'
import { Star, Quote, ChevronLeft, ChevronRight, ExternalLink, PenLine, AlertCircle } from 'lucide-react'
import SectionHeading from './SectionHeading.jsx'
import Reveal from './Reveal.jsx'
import { getGoogleReviews } from '../services/reviewsService.js'

// Fallback Google links when the API/place isn't configured.
const FALLBACK_REVIEWS_URL = 'https://www.google.com/maps/search/MA+Turf+Park+Madurai'

function Stars({ rating, className = 'h-4 w-4' }) {
  const rounded = Math.round(rating)
  return (
    <span className="inline-flex items-center gap-0.5 text-yellow-400">
      {Array.from({ length: 5 }).map((_, i) => (
        <Star key={i} className={`${className} ${i < rounded ? 'fill-yellow-400' : 'fill-transparent text-slate-300 dark:text-white/20'}`} />
      ))}
    </span>
  )
}

function Avatar({ name, photo }) {
  const [broken, setBroken] = useState(false)
  if (photo && !broken) {
    return <img src={photo} alt={name} referrerPolicy="no-referrer" onError={() => setBroken(true)} className="h-11 w-11 rounded-full object-cover" />
  }
  return (
    <span className="grid h-11 w-11 place-items-center rounded-full bg-gradient-to-br from-royal-600 to-sky-accent font-bold text-white shadow-neon">
      {(name || 'G').charAt(0).toUpperCase()}
    </span>
  )
}

export default function GoogleReviews() {
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [failed, setFailed] = useState(false)
  const trackRef = useRef(null)

  useEffect(() => {
    let active = true
    getGoogleReviews()
      .then((res) => {
        if (active) setData(res)
      })
      .catch(() => {
        if (active) setFailed(true)
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [])

  const scroll = (dir) => {
    const el = trackRef.current
    if (el) el.scrollBy({ left: dir * el.clientWidth * 0.9, behavior: 'smooth' })
  }

  const reviewsUrl = data?.googleReviewsUrl || FALLBACK_REVIEWS_URL
  const writeUrl = data?.writeReviewUrl || reviewsUrl
  const reviews = data?.reviews || []
  const unavailable = failed || !data?.available || reviews.length === 0

  return (
    <section id="testimonials" className="section-pad bg-royal-50/60 dark:bg-white/[0.02]">
      <div className="container-max">
        <Reveal>
          <SectionHeading
            eyebrow="⭐ Google Reviews"
            title="Trusted By Players Across Madurai"
            subtitle="See what our customers are saying on Google."
          />
        </Reveal>

        {/* Overall rating summary */}
        {!loading && !unavailable && (
          <Reveal>
            <div className="mx-auto mb-8 flex w-fit items-center gap-4 rounded-2xl glass-strong px-6 py-4">
              <span className="font-display text-4xl font-extrabold text-royal-600 dark:text-sky-accent">
                {Number(data.rating).toFixed(1)}
              </span>
              <div>
                <Stars rating={data.rating} className="h-5 w-5" />
                <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                  {data.totalReviews.toLocaleString('en-IN')} Google Reviews
                </p>
              </div>
            </div>
          </Reveal>
        )}

        {loading ? (
          <div className="grid gap-6 md:grid-cols-3">
            {[0, 1, 2].map((i) => (
              <div key={i} className="h-52 animate-pulse rounded-3xl glass" />
            ))}
          </div>
        ) : unavailable ? (
          <div className="glass-strong mx-auto max-w-lg rounded-3xl p-10 text-center">
            <div className="mx-auto mb-4 grid h-14 w-14 place-items-center rounded-full bg-amber-500/15 text-amber-500">
              <AlertCircle className="h-7 w-7" />
            </div>
            <h3 className="font-display text-lg font-bold">Unable to load reviews.</h3>
            <p className="mt-2 text-sm text-slate-500 dark:text-slate-400">You can still read our reviews on Google.</p>
            <a href={reviewsUrl} target="_blank" rel="noopener noreferrer" className="btn-neon mt-6 inline-flex">
              <ExternalLink className="h-4 w-4" /> View Google Reviews
            </a>
          </div>
        ) : (
          <div className="relative">
            {/* Carousel arrows */}
            <div className="mb-4 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => scroll(-1)}
                aria-label="Previous"
                className="grid h-10 w-10 place-items-center rounded-full glass text-royal-600 transition-colors hover:border-royal-400 dark:text-sky-accent"
              >
                <ChevronLeft className="h-5 w-5" />
              </button>
              <button
                type="button"
                onClick={() => scroll(1)}
                aria-label="Next"
                className="grid h-10 w-10 place-items-center rounded-full glass text-royal-600 transition-colors hover:border-royal-400 dark:text-sky-accent"
              >
                <ChevronRight className="h-5 w-5" />
              </button>
            </div>

            {/* Horizontally scrollable track: 1 / 2 / 3 cards visible */}
            <div ref={trackRef} className="no-scrollbar flex snap-x snap-mandatory gap-6 overflow-x-auto scroll-smooth pb-2">
              {reviews.map((r, i) => (
                <figure
                  key={`${r.authorName}-${i}`}
                  className="group flex w-[88%] shrink-0 snap-start flex-col rounded-3xl glass p-7 transition-all duration-300 ease-out hover:-translate-y-1.5 hover:shadow-neon hover:ring-1 hover:ring-royal-400/50 sm:w-[47%] lg:w-[31.8%]"
                >
                  <div className="flex items-center justify-between">
                    <Quote className="h-8 w-8 text-royal-500/30 dark:text-sky-accent/30" />
                    <span className="inline-flex items-center gap-1 rounded-full bg-royal-50 px-2.5 py-1 text-[10px] font-semibold text-royal-700 dark:bg-royal-600/15 dark:text-sky-accent">
                      <GoogleG /> Verified
                    </span>
                  </div>
                  <Stars rating={r.rating} />
                  <blockquote className="mt-3 flex-1 text-sm leading-relaxed text-slate-600 line-clamp-5 dark:text-slate-300">
                    {r.text || 'Rated on Google.'}
                  </blockquote>
                  <figcaption className="mt-6 flex items-center gap-3">
                    <Avatar name={r.authorName} photo={r.profilePhotoUrl} />
                    <span className="min-w-0">
                      <span className="block truncate font-semibold">{r.authorName}</span>
                      <span className="block text-xs text-slate-400">{r.relativeTime}</span>
                    </span>
                  </figcaption>
                </figure>
              ))}
            </div>
          </div>
        )}

        {/* View all + write review */}
        <div className="mt-10 flex flex-col items-center justify-center gap-3 sm:flex-row">
          <a href={reviewsUrl} target="_blank" rel="noopener noreferrer" className="btn-outline py-2.5 px-6 text-sm">
            View All Google Reviews <ExternalLink className="h-4 w-4" />
          </a>
          <a href={writeUrl} target="_blank" rel="noopener noreferrer" className="btn-neon py-2.5 px-6 text-sm">
            <PenLine className="h-4 w-4" /> Write a Google Review
          </a>
        </div>
      </div>
    </section>
  )
}

// Minimal multicolor Google "G" mark for the verified badge.
function GoogleG() {
  return (
    <svg viewBox="0 0 48 48" className="h-3 w-3">
      <path fill="#4285F4" d="M45 24c0-1.6-.1-3.1-.4-4.5H24v9h11.8c-.5 2.7-2 5-4.4 6.6v5.5h7.1C42.7 36.5 45 30.8 45 24z" />
      <path fill="#34A853" d="M24 46c5.9 0 10.9-2 14.5-5.4l-7.1-5.5c-2 1.3-4.5 2.1-7.4 2.1-5.7 0-10.5-3.8-12.2-9H4.5v5.7C8.1 41.2 15.4 46 24 46z" />
      <path fill="#FBBC05" d="M11.8 28.2c-.4-1.3-.7-2.7-.7-4.2s.2-2.9.7-4.2v-5.7H4.5C3 17.1 2 20.4 2 24s1 6.9 2.5 9.9l7.3-5.7z" />
      <path fill="#EA4335" d="M24 10.7c3.2 0 6.1 1.1 8.4 3.3l6.3-6.3C34.9 4.1 29.9 2 24 2 15.4 2 8.1 6.8 4.5 14.1l7.3 5.7c1.7-5.1 6.5-9.1 12.2-9.1z" />
    </svg>
  )
}
