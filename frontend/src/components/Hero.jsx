import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { CalendarCheck, ArrowRight } from 'lucide-react'
import { HERO_SLIDES } from '../data/site'

export default function Hero({ bannerImage }) {
  const [active, setActive] = useState(0)

  // A published HOME_HERO event banner replaces the default slideshow; it is
  // restored automatically once the event expires (backend stops returning it).
  const slides = bannerImage ? [bannerImage] : HERO_SLIDES

  useEffect(() => {
    if (slides.length <= 1) return undefined
    const timer = setInterval(() => setActive((prev) => (prev + 1) % slides.length), 4000)
    return () => clearInterval(timer)
  }, [slides.length])

  return (
    <section className="relative h-[76vh] min-h-[420px] lg:h-[calc(100vh-2.5rem)] w-full overflow-hidden">
      {/* Background slider */}
      {slides.map((src, i) => (
        <div
          key={src + i}
          className={`absolute inset-0 transition-opacity duration-[1500ms] ease-in-out ${
            i === active ? 'opacity-100' : 'opacity-0'
          }`}
        >
          <img
            src={src}
            alt="MA Turf Park"
            className={`h-full w-full object-cover ${i === active ? 'animate-slowZoom' : ''}`}
          />
        </div>
      ))}

      {/* Overlay — dark gradient for readability (left → right) */}
      <div
        className="absolute inset-0"
        style={{
          background:
            'linear-gradient(to right, rgba(0,0,0,0.78), rgba(0,0,0,0.45))',
        }}
      />
      <div className="absolute inset-0 bg-gradient-to-b from-navy-950/40 via-transparent to-navy-950/85" />
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_rgba(163,230,53,0.18),_transparent_55%)]" />

      {/* Content */}
      <div className="relative z-10 h-full container-max px-5 sm:px-8 lg:px-16 flex flex-col justify-center">
        <div className="max-w-3xl">
          <h1
            className="font-display font-extrabold text-white leading-[1.05] text-[2rem] sm:text-6xl lg:text-7xl break-words animate-fadeUp"
            style={{ animationDelay: '0.1s' }}
          >
            Play. <br />
            Train. <br />
            <span
              className="text-gradient"
              style={{ textShadow: '0 0 30px rgba(163,230,53,0.4)' }}
            >
              Win Under the Lights.
            </span>
          </h1>

          <p
            className="mt-4 text-slate-200 text-sm sm:text-lg max-w-xl animate-fadeUp"
            style={{ animationDelay: '0.2s' }}
          >
            Welcome to MA Turf Park, Madurai's premium destination for Football 5s,
            Football 7s and Box Cricket. Book floodlit arenas in seconds.
          </p>

          <div
            className="mt-6 flex flex-wrap gap-3 sm:gap-4 animate-fadeUp"
            style={{ animationDelay: '0.3s' }}
          >
            <Link to="/booking" className="btn-neon">
              <CalendarCheck className="h-5 w-5" /> Book Now
            </Link>
            <a href="#turfs" className="btn-outline !border-white !text-white hover:!bg-white hover:!text-navy-900">
              Explore Turfs <ArrowRight className="h-5 w-5" />
            </a>
          </div>
        </div>
      </div>

      {/* Slider dots */}
      <div className="absolute bottom-8 left-1/2 -translate-x-1/2 z-10 flex gap-2">
        {slides.length > 1 && slides.map((_, i) => (
          <button
            key={i}
            onClick={() => setActive(i)}
            aria-label={`Slide ${i + 1}`}
            className={`h-2 rounded-full transition-all duration-300 ${
              i === active ? 'w-8 bg-sky-accent' : 'w-2 bg-white/50 hover:bg-white'
            }`}
          />
        ))}
      </div>
    </section>
  )
}
