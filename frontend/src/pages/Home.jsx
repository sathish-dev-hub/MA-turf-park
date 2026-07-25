import { Link } from 'react-router-dom'
import {
  Trophy,
  Users,
  Target,
  HeartHandshake,
  ArrowRight,
  CalendarCheck,
  Star,
} from 'lucide-react'
import Hero from '../components/Hero.jsx'
import SectionHeading from '../components/SectionHeading.jsx'
import TurfCard from '../components/TurfCard.jsx'
import FacilityCard from '../components/FacilityCard.jsx'
import Reveal from '../components/Reveal.jsx'
import Counter from '../components/Counter.jsx'
import EventAnnouncement from '../components/EventAnnouncement.jsx'
import GoogleReviews from '../components/GoogleReviews.jsx'
import useActiveEvents from '../hooks/useActiveEvents.js'
import { mediaUrl } from '../lib/api.js'
import { turfs } from '../data/turfs'
import { FACILITIES } from '../data/facilities'
import { SITE } from '../data/site'

const STATS = [
  { icon: Trophy, value: '2', label: 'Premium Arenas' },
  { icon: Users, value: '570+', label: 'Happy Players' },
  { icon: Target, value: '4.8★', label: 'Avg. Rating' },
  { icon: HeartHandshake, value: '16hrs', label: 'Open Daily' },
]

export default function Home() {
  const { at } = useActiveEvents()
  const heroEvent = at('HOME_HERO').find((e) => e.bannerMediaId)
  const announcement = at('HOME_ANNOUNCEMENT')[0]

  return (
    <div>
      <Hero bannerImage={heroEvent ? mediaUrl(heroEvent.bannerMediaId) : null} />

      {/* Stats strip — pulled up to overlap the hero */}
      <section className="relative z-20 -mt-12 px-5 sm:px-8 lg:px-16">
        <div className="max-w-5xl mx-auto glass-strong rounded-3xl p-4 sm:p-5 grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
          {STATS.map((s) => (
            <div key={s.label} className="flex items-center gap-3">
              <div className="grid h-10 w-10 place-items-center rounded-2xl bg-gradient-to-br from-royal-600 to-sky-accent text-white shadow-neon">
                <s.icon className="h-5 w-5" />
              </div>
              <div>
                <p className="font-display text-xl font-extrabold leading-none">{s.value}</p>
                <p className="text-[11px] text-slate-500 dark:text-slate-400">{s.label}</p>
              </div>
            </div>
          ))}
        </div>
      </section>

      {announcement && <EventAnnouncement event={announcement} />}

      {/* Turfs */}
      <section id="turfs" className="px-5 sm:px-8 lg:px-16 pt-14 lg:pt-20 pb-16 lg:pb-24">
        <div className="container-max">
          <SectionHeading
            eyebrow="Our Arenas"
            title="Premium Turf Facilities"
            subtitle="World-class floodlit arenas for football and box cricket — built for champions of every level."
          />
          <div className="grid gap-7 sm:grid-cols-2 lg:grid-cols-3">
            {turfs.map((turf, i) => (
              <Reveal key={turf.id} delay={i * 100} className="h-full">
                <div className="h-full">
                  <TurfCard turf={turf} />
                </div>
              </Reveal>
            ))}
          </div>
        </div>
      </section>

      {/* About */}
      <section id="about" className="section-pad bg-royal-50/60 dark:bg-white/[0.02]">
        <div className="container-max grid lg:grid-cols-2 gap-12 items-center">
          <div className="relative">
            <div className="grid grid-cols-2 gap-4">
              <img
                src="/images/football-night.png"
                alt="Football turf"
                className="rounded-3xl object-cover h-56 w-full shadow-glass"
              />
              <img
                src="/images/cricket-night.png"
                alt="Cricket arena"
                className="rounded-3xl object-cover h-56 w-full mt-8 shadow-glass"
              />
              <img
                src="/images/football-day.png"
                alt="Football day arena"
                className="rounded-3xl object-cover h-56 w-full -mt-4 shadow-glass"
              />
              <img
                src="/images/arena-day.png"
                alt="Arena"
                className="rounded-3xl object-cover h-56 w-full mt-4 shadow-glass"
              />
            </div>
            <div className="absolute -bottom-5 -left-2 glass-strong rounded-2xl px-5 py-4 flex items-center gap-3 animate-float">
              <Trophy className="h-8 w-8 text-royal-600 dark:text-sky-accent" />
              <div>
                <p className="font-display font-extrabold text-lg leading-none">Excellence</p>
                <p className="text-xs text-slate-500">in every game</p>
              </div>
            </div>
          </div>

          <div>
            <SectionHeading
              center={false}
              eyebrow="About Us"
              title="Where Every Match Feels Like a Final"
            />
            <div className="space-y-4 text-slate-600 dark:text-slate-300 leading-relaxed">
              <p>
                MA Turf Park is a premium sports destination in Aalampatti, Madurai, offering
                world-class floodlit arenas for Football 5s, Football 7s and Box Cricket players
                of all ages.
              </p>
              <p>
                We focus on fitness, teamwork and excellence through professional infrastructure,
                spotless facilities and a welcoming, game-day atmosphere.
              </p>
              <p>
                Our mission is to deliver high-quality sporting experiences that inspire athletes
                and bring the community together.
              </p>
            </div>
            <div className="flex flex-wrap gap-4 mt-8">
              <Link to="/booking" className="btn-neon">
                <CalendarCheck className="h-5 w-5" /> Book a Slot
              </Link>
              <Link to="/gallery" className="btn-outline">
                View Gallery <ArrowRight className="h-5 w-5" />
              </Link>
            </div>
          </div>
        </div>
      </section>

      {/* Facilities */}
      <section id="facilities" className="section-pad">
        <div className="container-max">
          <SectionHeading
            eyebrow="Facilities"
            title="Everything You Need On-Site"
            subtitle="Premium amenities to make every visit comfortable and convenient."
          />
          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-5">
            {FACILITIES.map((f, i) => (
              <Reveal key={f.name} delay={i * 70}>
                <FacilityCard facility={f} />
              </Reveal>
            ))}
          </div>
        </div>
      </section>

      {/* Live Google Reviews (replaces static testimonials) */}
      <GoogleReviews />

      {/* CTA */}
      <section className="px-5 sm:px-8 lg:px-16 pb-20">
        <Reveal className="container-max relative overflow-hidden rounded-3xl bg-gradient-to-r from-royal-700 via-royal-600 to-sky-accent p-8 sm:p-14 text-center text-white shadow-neon-strong">
          <div className="absolute inset-0 bg-[radial-gradient(circle_at_top_right,_rgba(255,255,255,0.25),_transparent_50%)]" />
          {/* floating glow blobs */}
          <span className="pointer-events-none absolute -top-10 -left-10 h-40 w-40 rounded-full bg-sky-accent/30 blur-3xl animate-float" />
          <span className="pointer-events-none absolute -bottom-12 right-0 h-44 w-44 rounded-full bg-white/20 blur-3xl animate-float" style={{ animationDelay: '1.5s' }} />

          <div className="relative">
            <span className="inline-flex items-center gap-2 rounded-full bg-white/15 backdrop-blur border border-white/25 px-4 py-1.5 text-xs sm:text-sm font-medium">
              <Star className="h-4 w-4 fill-yellow-300 text-yellow-300" />
              Trusted by 570+ Players in Madurai
            </span>

            <h2 className="mt-5 font-display text-3xl sm:text-4xl font-extrabold">
              Ready to Play at MA Turf Park?
            </h2>
            <p className="mt-3 text-white/90 max-w-xl mx-auto">
              Reserve your arena in seconds. Open every day from 6:00 AM to 10:00 PM.
            </p>

            {/* Animated counters */}
            <div className="mt-8 grid grid-cols-3 gap-3 sm:gap-6 max-w-xl mx-auto">
              {[
                { end: 570, suffix: '+', label: 'Happy Players' },
                { end: 2, suffix: '', label: 'Premium Arenas' },
                { end: 16, suffix: 'hrs', label: 'Open Daily' },
              ].map((c) => (
                <div key={c.label} className="rounded-2xl bg-white/10 backdrop-blur border border-white/15 py-4 px-2">
                  <Counter
                    end={c.end}
                    suffix={c.suffix}
                    className="font-display text-2xl sm:text-3xl font-extrabold"
                  />
                  <p className="mt-1 text-[11px] sm:text-xs text-white/80">{c.label}</p>
                </div>
              ))}
            </div>

            <div className="mt-8 flex flex-col sm:flex-row flex-wrap justify-center gap-3 sm:gap-4">
              <Link
                to="/booking"
                className="inline-flex items-center justify-center gap-2 rounded-full bg-white text-royal-700 font-semibold px-8 py-3 shadow-lg transition-transform duration-300 hover:-translate-y-0.5 hover:scale-[1.03]"
              >
                <CalendarCheck className="h-5 w-5" /> Book Now
              </Link>
              <a
                href={`tel:${SITE.phoneRaw}`}
                className="inline-flex items-center justify-center gap-2 rounded-full border-2 border-white text-white font-semibold px-8 py-3 transition-colors duration-300 hover:bg-white/10"
              >
                Call {SITE.phoneDisplay}
              </a>
            </div>
          </div>
        </Reveal>
      </section>
    </div>
  )
}
