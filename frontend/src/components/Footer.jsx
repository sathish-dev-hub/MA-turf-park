import { Link } from 'react-router-dom'
import { Phone, Mail, MapPin, Clock, Instagram, Facebook } from 'lucide-react'
import { SITE } from '../data/site'
import { turfs } from '../data/turfs'

export default function Footer() {
  return (
    <footer className="relative mt-auto bg-navy-900 text-slate-300">
      <div className="absolute inset-x-0 top-0 h-px bg-gradient-to-r from-transparent via-sky-accent to-transparent" />
      <div className="container-max px-5 sm:px-8 lg:px-16 py-14 grid gap-10 md:grid-cols-2 lg:grid-cols-4">
        <div>
          <div className="flex items-center gap-3 mb-4">
            <img
              src="/images/logo-transparent.png"
              alt="MA Turf Park"
              className="h-14 w-14 rounded-full object-contain ring-2 ring-sky-accent/40"
            />
            <div>
              <p className="font-display font-extrabold text-white">MA TURF</p>
              <p className="text-[11px] uppercase tracking-[0.25em] text-sky-accent">
                Turf Park
              </p>
            </div>
          </div>
          <p className="text-sm text-slate-400 leading-relaxed">
            Madurai's premium destination for Football 5s, Football 7s & Box Cricket.
            Play. Train. Win. Under the lights.
          </p>
          <div className="flex gap-3 mt-5">
            <a href="#" className="h-10 w-10 grid place-items-center rounded-full bg-white/5 hover:bg-royal-600 transition-colors">
              <Instagram className="h-5 w-5" />
            </a>
            <a href="#" className="h-10 w-10 grid place-items-center rounded-full bg-white/5 hover:bg-royal-600 transition-colors">
              <Facebook className="h-5 w-5" />
            </a>
          </div>
        </div>

        <div>
          <h4 className="text-white font-semibold mb-4">Quick Links</h4>
          <ul className="space-y-2 text-sm">
            {[
              { to: '/', label: 'Home' },
              { to: '/gallery', label: 'Gallery' },
              { to: '/booking', label: 'Book a Slot' },
              { to: '/contact', label: 'Contact Us' },
              { to: '/admin', label: 'Admin Dashboard' },
            ].map((l) => (
              <li key={l.to}>
                <Link to={l.to} className="hover:text-sky-accent transition-colors">
                  {l.label}
                </Link>
              </li>
            ))}
          </ul>
        </div>

        <div>
          <h4 className="text-white font-semibold mb-4">Our Turfs</h4>
          <ul className="space-y-2 text-sm">
            {turfs.map((t) => (
              <li key={t.id}>
                <Link to={`/turf/${t.slug}`} className="hover:text-sky-accent transition-colors">
                  {t.name}
                </Link>
              </li>
            ))}
          </ul>
        </div>

        <div>
          <h4 className="text-white font-semibold mb-4">Get in Touch</h4>
          <ul className="space-y-3 text-sm">
            <li className="flex gap-3">
              <MapPin className="h-5 w-5 text-sky-accent shrink-0" />
              <span>
                {SITE.address.line1} {SITE.address.line2}<br />
                {SITE.address.line3} {SITE.address.line4}
              </span>
            </li>
            <li className="flex gap-3 items-center">
              <Phone className="h-5 w-5 text-sky-accent shrink-0" />
              <a href={`tel:${SITE.phoneRaw}`} className="hover:text-sky-accent">{SITE.phoneDisplay}</a>
            </li>
            <li className="flex gap-3 items-center">
              <Mail className="h-5 w-5 text-sky-accent shrink-0" />
              <a href={`mailto:${SITE.email}`} className="hover:text-sky-accent break-all">{SITE.email}</a>
            </li>
            <li className="flex gap-3 items-center">
              <Clock className="h-5 w-5 text-sky-accent shrink-0" />
              <span>{SITE.hours}</span>
            </li>
          </ul>
        </div>
      </div>

      <div className="border-t border-white/10">
        <div className="container-max px-5 sm:px-8 lg:px-16 py-5 flex flex-col sm:flex-row items-center justify-between gap-2 text-xs text-slate-500">
          <p>© {new Date().getFullYear()} MA Turf Park. All rights reserved.</p>
          <p>Aalampatti, Madurai, Tamil Nadu</p>
        </div>
      </div>
    </footer>
  )
}
