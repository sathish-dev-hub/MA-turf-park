import { Link } from 'react-router-dom'
import { Trophy, CalendarDays, ArrowRight, ExternalLink } from 'lucide-react'
import { mediaUrl } from '../lib/api.js'
import { formatDate } from '../lib/whatsapp.js'

// Home-page announcement card for an active tournament/event.
export default function EventAnnouncement({ event }) {
  if (!event) return null
  const poster = event.posterMediaId ? mediaUrl(event.posterMediaId) : null

  return (
    <section className="relative z-20 px-5 sm:px-8 lg:px-16 pt-14">
      <div className="container-max">
        <div className="glass-strong overflow-hidden rounded-3xl">
          <div className="grid gap-0 sm:grid-cols-[220px_1fr]">
            {poster ? (
              <img src={poster} alt={event.title} className="h-56 w-full object-cover sm:h-full" />
            ) : (
              <div className="grid h-56 place-items-center bg-gradient-to-br from-royal-600 to-sky-accent text-white sm:h-full">
                <Trophy className="h-16 w-16" />
              </div>
            )}
            <div className="p-6 sm:p-8">
              <span className="chip mb-3">
                <Trophy className="h-4 w-4" /> Upcoming Tournament
              </span>
              <h3 className="font-display text-2xl font-extrabold sm:text-3xl">{event.title}</h3>
              <p className="mt-2 flex items-center gap-2 text-sm text-slate-500 dark:text-slate-400">
                <CalendarDays className="h-4 w-4" /> {formatDate(event.eventDate)}
              </p>
              {event.description && (
                <p className="mt-3 line-clamp-3 text-sm text-slate-600 dark:text-slate-300">{event.description}</p>
              )}
              <div className="mt-6 flex flex-wrap gap-3">
                {event.registrationLink && (
                  <a href={event.registrationLink} target="_blank" rel="noopener noreferrer" className="btn-neon py-2.5 px-6 text-sm">
                    Register Now <ExternalLink className="h-4 w-4" />
                  </a>
                )}
                <Link to={`/events/${event.id}`} className="btn-outline py-2.5 px-6 text-sm">
                  View Details <ArrowRight className="h-4 w-4" />
                </Link>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  )
}
