import { ShieldCheck, Zap, CalendarCheck } from 'lucide-react'
import { SITE } from '../data/site.js'

// LOBBI-style split-screen auth frame: full-height hero image on the left,
// login/register panel on the right. Branding is intentionally omitted here —
// the global Navbar already shows the single MA Turf logo across every page.
const HERO_IMAGE = '/images/football-night.png'

const HIGHLIGHTS = [
  { icon: CalendarCheck, text: 'Instant slot booking, 6 AM – 10 PM' },
  { icon: Zap, text: 'FIFA-grade turf under bright floodlights' },
  { icon: ShieldCheck, text: 'Secure WhatsApp OTP verification' },
]

export default function AuthLayout({ children }) {
  return (
    <section className="relative grid min-h-screen md:grid-cols-[40%_60%] lg:grid-cols-2">
      {/* Left — full-height hero. Hidden on phones (single logo lives in the
          Navbar); a narrower panel on tablet; a full 50% split on desktop. */}
      <aside className="relative hidden overflow-hidden md:block">
        <div className="absolute inset-0 bg-gradient-to-br from-navy-950 via-royal-900 to-navy-950" />
        <img
          src={HERO_IMAGE}
          alt="MA Turf Park football arena at night"
          onError={(e) => {
            e.currentTarget.style.display = 'none'
          }}
          className="absolute inset-0 h-full w-full object-cover opacity-60 animate-slowZoom"
        />
        <div className="absolute inset-0 bg-gradient-to-t from-navy-950 via-navy-950/40 to-navy-950/70" />

        <div className="relative z-10 flex h-full flex-col p-8 lg:p-12 xl:p-16 text-white">
          <div className="my-auto max-w-md">
            <h2 className="font-display text-3xl lg:text-4xl xl:text-5xl font-extrabold leading-tight">
              Play. Train. <span className="text-gradient">Win.</span>
              <br />
              Under the Lights.
            </h2>
            <p className="mt-4 text-white/70">
              Book Madurai&rsquo;s premium football &amp; box-cricket arenas in seconds. Your pitch
              is one tap away.
            </p>
            <ul className="mt-8 space-y-3">
              {HIGHLIGHTS.map(({ icon: Icon, text }) => (
                <li key={text} className="flex items-center gap-3 text-sm text-white/85">
                  <span className="grid h-9 w-9 shrink-0 place-items-center rounded-xl bg-white/10 text-sky-accent ring-1 ring-white/15">
                    <Icon className="h-4 w-4" />
                  </span>
                  {text}
                </li>
              ))}
            </ul>
          </div>

          <p className="text-xs text-white/50">
            &copy; {new Date().getFullYear()} {SITE.name}. {SITE.location}.
          </p>
        </div>
      </aside>

      {/* Right — form panel */}
      <div className="relative flex items-center justify-center px-5 py-24 sm:px-10">
        <div className="w-full max-w-md">{children}</div>
      </div>
    </section>
  )
}
