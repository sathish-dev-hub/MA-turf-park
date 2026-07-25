import { useEffect, useState } from 'react'
import { useParams, Link } from 'react-router-dom'
import {
  Trophy,
  CalendarDays,
  ExternalLink,
  ArrowLeft,
  MapPin,
  MessageCircle,
} from 'lucide-react'
import { getEvent } from '../services/eventService.js'
import { mediaUrl, ApiError } from '../lib/api.js'
import { formatDate } from '../lib/whatsapp.js'

// Public tournament/event details page. Reached from the Home announcement and
// the Booking-page notice via /events/:id.
export default function EventDetails() {
  const { id } = useParams()
  const [event, setEvent] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  useEffect(() => {
    let active = true
    setLoading(true)
    setError(null)
    getEvent(id)
      .then((data) => {
        if (active) setEvent(data)
      })
      .catch((err) => {
        if (!active) return
        const msg = err instanceof ApiError ? err.message : 'Could not load this event.'
        setError(msg)
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [id])

  if (loading) {
    return (
      <div className="container-max px-5 flex min-h-[70svh] items-center justify-center pt-28">
        <p className="text-slate-500 dark:text-slate-400">Loading event…</p>
      </div>
    )
  }

  if (error || !event) {
    return (
      <div className="container-max px-5 flex min-h-[70svh] flex-col items-center justify-center pt-28 text-center">
        <div className="grid h-16 w-16 place-items-center rounded-full bg-royal-500/15 text-royal-600 dark:text-sky-accent">
          <Trophy className="h-8 w-8" />
        </div>
        <h1 className="mt-5 font-display text-2xl font-bold">Event not available</h1>
        <p className="mt-2 max-w-sm text-slate-500 dark:text-slate-400">
          {error || 'This tournament may have ended or is no longer published.'}
        </p>
        <Link to="/" className="btn-neon mt-7">
          <ArrowLeft className="h-4 w-4" /> Back to Home
        </Link>
      </div>
    )
  }

  const banner = event.bannerMediaId ? mediaUrl(event.bannerMediaId) : null
  const poster = event.posterMediaId ? mediaUrl(event.posterMediaId) : null
  const hero = banner || poster

  return (
    <div className="pt-28 section-pad">
      <div className="container-max max-w-5xl">
        <Link
          to="/"
          className="mb-6 inline-flex items-center gap-1.5 text-sm font-medium text-slate-500 transition-colors hover:text-royal-600 dark:text-slate-400 dark:hover:text-sky-accent"
        >
          <ArrowLeft className="h-4 w-4" /> Back to Home
        </Link>

        <article className="glass-strong overflow-hidden rounded-3xl">
          {hero ? (
            <div className="relative">
              <img src={hero} alt={event.title} className="h-64 w-full object-cover sm:h-80 lg:h-96" />
              <div className="absolute inset-0 bg-gradient-to-t from-navy-950/80 via-navy-950/20 to-transparent" />
              <div className="absolute inset-x-0 bottom-0 p-6 sm:p-8">
                <span className="chip mb-3">
                  <Trophy className="h-4 w-4" /> Tournament
                </span>
                <h1 className="font-display text-3xl font-extrabold text-white drop-shadow sm:text-4xl">
                  {event.title}
                </h1>
              </div>
            </div>
          ) : (
            <div className="grid h-56 place-items-center bg-gradient-to-br from-royal-600 to-sky-accent text-white">
              <Trophy className="h-16 w-16" />
            </div>
          )}

          <div className="p-6 sm:p-8 lg:p-10">
            {!hero && (
              <>
                <span className="chip mb-3">
                  <Trophy className="h-4 w-4" /> Tournament
                </span>
                <h1 className="font-display text-3xl font-extrabold sm:text-4xl">{event.title}</h1>
              </>
            )}

            <div className="mt-4 flex flex-wrap items-center gap-x-6 gap-y-2 text-sm text-slate-500 dark:text-slate-400">
              <span className="inline-flex items-center gap-2">
                <CalendarDays className="h-4 w-4 text-royal-500" /> {formatDate(event.eventDate)}
              </span>
              {event.blockTurfSlug && (
                <span className="inline-flex items-center gap-2">
                  <MapPin className="h-4 w-4 text-royal-500" /> {event.blockTurfSlug}
                </span>
              )}
            </div>

            {event.description && (
              <p className="mt-6 whitespace-pre-line text-base leading-relaxed text-slate-600 dark:text-slate-300">
                {event.description}
              </p>
            )}

            {/* Poster shown alongside details when a distinct banner is used as the hero. */}
            {poster && banner && (
              <div className="mt-8">
                <h2 className="font-display text-lg font-bold">Event Poster</h2>
                <img
                  src={poster}
                  alt={`${event.title} poster`}
                  className="mt-3 w-full max-w-sm rounded-2xl object-cover"
                />
              </div>
            )}

            <div className="mt-8 flex flex-wrap gap-3 border-t border-slate-200/60 pt-6 dark:border-white/10">
              {event.registrationLink ? (
                <a
                  href={event.registrationLink}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="btn-neon"
                >
                  Register Now <ExternalLink className="h-4 w-4" />
                </a>
              ) : (
                <Link to="/booking" className="btn-neon">
                  Book a Slot <ArrowLeft className="h-4 w-4 rotate-180" />
                </Link>
              )}
              <Link to="/contact" className="btn-outline">
                <MessageCircle className="h-4 w-4" /> Contact Us
              </Link>
            </div>
          </div>
        </article>
      </div>
    </div>
  )
}
