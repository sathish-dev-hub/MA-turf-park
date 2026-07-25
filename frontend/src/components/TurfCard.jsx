import { useState } from 'react'
import { useNavigate, Link } from 'react-router-dom'
import { Eye, CalendarCheck, X, Check, IndianRupee, ArrowRight } from 'lucide-react'

// Shared "SportCard" design from the THARASA library, adapted to MA Turf's turf data.
export default function TurfCard({ turf }) {
  const [open, setOpen] = useState(false)
  const navigate = useNavigate()

  const image = turf.image || turf.gallery?.[0]
  const features = turf.features || turf.highlights || []
  const pricing = turf.pricing || [
    { label: 'Weekdays', value: `₹${turf.priceWeekday}` },
    { label: 'Weekends', value: `₹${turf.priceWeekend}` },
  ]

  const goBook = () => navigate(`/booking?turf=${turf.id}`)

  return (
    <>
      <article className="group relative glass rounded-3xl overflow-hidden flex flex-col h-full transition-all duration-300 ease-out hover:-translate-y-2 hover:shadow-neon">
        {/* glow ring on hover */}
        <span className="pointer-events-none absolute inset-0 rounded-3xl ring-1 ring-transparent group-hover:ring-royal-400/50 transition-all duration-300" />

        <div className="relative h-48 overflow-hidden">
          <img
            src={image}
            alt={turf.name}
            className="h-full w-full object-cover transition-transform duration-500 ease-out group-hover:scale-105"
          />
          <div className="absolute inset-0 bg-gradient-to-t from-navy-950/85 via-navy-900/20 to-transparent" />

          {/* price badge */}
          <span className="absolute top-3 right-3 rounded-full bg-white/90 dark:bg-navy-900/80 backdrop-blur px-3 py-1 text-xs font-bold text-royal-700 dark:text-sky-accent shadow">
            From {pricing[0].value}
          </span>

          {/* sport badge */}
          <span className="absolute top-3 left-3 rounded-full bg-royal-600/90 text-white px-3 py-1 text-xs font-bold shadow">
            {turf.sport}
          </span>

          <h3 className="absolute bottom-3 left-4 right-4 font-display text-xl font-bold text-white drop-shadow">
            {turf.name}
          </h3>
        </div>

        <div className="p-5 flex flex-col flex-1">
          <p className="text-slate-500 dark:text-slate-400 text-sm leading-relaxed">
            {turf.tagline || turf.description}
          </p>

          <div className="flex flex-wrap gap-1.5 mt-3">
            {features.map((f) => (
              <span key={f} className="text-[11px] font-medium chip py-1 px-2.5">
                {f}
              </span>
            ))}
          </div>

          {/* pricing strip */}
          <div className="mt-auto pt-4 flex flex-wrap items-center gap-x-4 gap-y-1 border-t border-slate-200/70 dark:border-white/10 mt-5">
            {pricing.map((p) => (
              <div key={p.label} className="leading-tight">
                <span className="font-display text-lg font-extrabold text-royal-600 dark:text-sky-accent">
                  {p.value}
                </span>
                <span className="ml-1 text-[11px] text-slate-400">/ {p.label}</span>
              </div>
            ))}
          </div>

          {/* actions */}
          <div className="mt-4 flex items-center gap-2.5">
            <button
              onClick={() => setOpen(true)}
              className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-slate-200 dark:border-white/10 px-3 py-2.5 text-sm font-semibold text-slate-600 dark:text-slate-300 whitespace-nowrap transition-all hover:border-royal-400 hover:text-royal-600 dark:hover:text-sky-accent"
            >
              <Eye className="h-4 w-4" /> Details
            </button>
            <button
              onClick={goBook}
              className="btn-neon flex-1 py-2.5 px-4 text-sm whitespace-nowrap transition-transform duration-300 hover:scale-[1.03]"
            >
              <CalendarCheck className="h-4 w-4" /> Book Now
            </button>
          </div>
        </div>
      </article>

      {open && (
        <div
          className="fixed inset-0 z-[60] grid place-items-center p-4 bg-navy-950/70 backdrop-blur-sm animate-fadeIn"
          onClick={() => setOpen(false)}
        >
          <div
            className="glass-strong relative w-full max-w-lg rounded-3xl overflow-hidden animate-fadeUp"
            onClick={(e) => e.stopPropagation()}
          >
            <button
              onClick={() => setOpen(false)}
              className="absolute top-4 right-4 z-10 h-9 w-9 grid place-items-center rounded-full bg-white/80 text-navy-900 hover:bg-white"
            >
              <X className="h-5 w-5" />
            </button>
            <img src={image} alt={turf.name} className="h-56 w-full object-cover" />
            <div className="p-6">
              <h3 className="font-display text-2xl font-bold">{turf.name}</h3>
              <p className="mt-2 text-slate-500 dark:text-slate-400">{turf.description}</p>

              <div className="mt-5 grid grid-cols-2 gap-3">
                {pricing.map((p) => (
                  <div
                    key={p.label}
                    className="rounded-2xl border border-royal-100 dark:border-white/10 p-4 text-center"
                  >
                    <div className="flex items-center justify-center text-2xl font-extrabold text-royal-600 dark:text-sky-accent">
                      <IndianRupee className="h-5 w-5" />
                      {String(p.value).replace('₹', '')}
                    </div>
                    <p className="text-xs uppercase tracking-wide text-slate-500 mt-1">
                      {p.label}
                    </p>
                  </div>
                ))}
              </div>

              <ul className="mt-5 space-y-2">
                {features.map((f) => (
                  <li key={f} className="flex items-center gap-2 text-sm">
                    <Check className="h-4 w-4 text-green-500" /> {f}
                  </li>
                ))}
              </ul>

              <div className="mt-6 flex flex-col sm:flex-row gap-3">
                <button onClick={goBook} className="btn-neon flex-1">
                  <CalendarCheck className="h-4 w-4" /> Book {turf.sport}
                </button>
                {turf.slug && (
                  <Link to={`/turf/${turf.slug}`} className="btn-outline flex-1">
                    Full Details <ArrowRight className="h-4 w-4" />
                  </Link>
                )}
              </div>
            </div>
          </div>
        </div>
      )}
    </>
  )
}
