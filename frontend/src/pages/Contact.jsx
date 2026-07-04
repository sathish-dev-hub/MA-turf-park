import { useState } from 'react'
import {
  MapPin,
  Phone,
  Mail,
  Clock,
  Send,
  MessageCircle,
  User,
  CheckCircle2,
} from 'lucide-react'
import SectionHeading from '../components/SectionHeading.jsx'
import { SITE } from '../data/site'
import { submitContact } from '../services/contactService.js'
import { ApiError } from '../lib/api.js'
import { useToast } from '../context/ToastContext.jsx'

export default function Contact() {
  const toast = useToast()
  const [form, setForm] = useState({ name: '', email: '', message: '' })
  const [sent, setSent] = useState(false)
  const [sending, setSending] = useState(false)

  const update = (k, v) => setForm((f) => ({ ...f, [k]: v }))

  const handleSubmit = async (e) => {
    e.preventDefault()
    setSending(true)
    try {
      await submitContact({
        name: form.name.trim(),
        email: form.email.trim() || undefined,
        message: form.message.trim(),
      })
      setSent(true)
      toast.success("Message sent! We'll get back to you shortly.")
      setTimeout(() => setSent(false), 5000)
      setForm({ name: '', email: '', message: '' })
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not send message. Please try again.')
    } finally {
      setSending(false)
    }
  }

  const cards = [
    {
      icon: MapPin,
      title: 'Visit Us',
      lines: [SITE.address.line1, SITE.address.line2, SITE.address.line3, SITE.address.line4],
    },
    {
      icon: Phone,
      title: 'Call Us',
      lines: [SITE.phoneDisplay, SITE.phoneAlt],
      href: `tel:${SITE.phoneRaw}`,
    },
    {
      icon: Mail,
      title: 'Email Us',
      lines: [SITE.email],
      href: `mailto:${SITE.email}`,
    },
    {
      icon: Clock,
      title: 'Open Hours',
      lines: ['Every Day', '6:00 AM – 10:00 PM'],
    },
  ]

  return (
    <div className="pt-28 section-pad">
      <div className="container-max">
        <SectionHeading
          eyebrow="Contact"
          title="Get In Touch"
          subtitle="Have a question or want to book a slot? We'd love to hear from you."
        />

        <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-5 mb-12">
          {cards.map((c) => (
            <div key={c.title} className="glass rounded-3xl p-6 text-center hover:-translate-y-1 transition-transform duration-300">
              <div className="mx-auto mb-4 grid h-14 w-14 place-items-center rounded-2xl bg-gradient-to-br from-royal-600 to-sky-accent text-white shadow-neon">
                <c.icon className="h-7 w-7" />
              </div>
              <h3 className="font-semibold mb-2">{c.title}</h3>
              {c.href ? (
                <a href={c.href} className="text-sm text-royal-600 dark:text-sky-accent hover:underline break-words">
                  {c.lines.join(' · ')}
                </a>
              ) : (
                <div className="text-sm text-slate-500 dark:text-slate-400 leading-relaxed">
                  {c.lines.map((l, i) => (
                    <p key={i}>{l}</p>
                  ))}
                </div>
              )}
            </div>
          ))}
        </div>

        <div className="grid lg:grid-cols-2 gap-8">
          {/* Form */}
          <div className="glass-strong rounded-3xl p-6 sm:p-8">
            <h3 className="font-display text-2xl font-bold mb-2">Send a Message</h3>
            <p className="text-sm text-slate-500 dark:text-slate-400 mb-6">
              Fill the form and our team will reach out to you shortly.
            </p>
            {sent ? (
              <div className="flex flex-col items-center justify-center py-10 text-center">
                <span className="grid h-16 w-16 place-items-center rounded-full bg-green-500/15 text-green-500">
                  <CheckCircle2 className="h-9 w-9" />
                </span>
                <h4 className="mt-5 font-display text-xl font-bold">Message sent!</h4>
                <p className="mt-2 text-sm text-slate-500 dark:text-slate-400">
                  Thanks for reaching out — we'll get back to you soon.
                </p>
                <button onClick={() => setSent(false)} className="btn-outline mt-6">
                  Send another
                </button>
              </div>
            ) : (
              <form onSubmit={handleSubmit} className="space-y-5">
                <div className="relative">
                  <User className="absolute left-3.5 top-1/2 -translate-y-1/2 h-5 w-5 text-royal-500" />
                  <input
                    required
                    value={form.name}
                    onChange={(e) => update('name', e.target.value)}
                    placeholder="Your name"
                    className="w-full rounded-xl border border-slate-200 dark:border-white/10 bg-white/70 dark:bg-white/5 px-4 py-3 pl-11 outline-none focus:ring-2 focus:ring-royal-500"
                  />
                </div>
                <div className="relative">
                  <Mail className="absolute left-3.5 top-1/2 -translate-y-1/2 h-5 w-5 text-royal-500" />
                  <input
                    type="email"
                    value={form.email}
                    onChange={(e) => update('email', e.target.value)}
                    placeholder="Your email (optional)"
                    className="w-full rounded-xl border border-slate-200 dark:border-white/10 bg-white/70 dark:bg-white/5 px-4 py-3 pl-11 outline-none focus:ring-2 focus:ring-royal-500"
                  />
                </div>
                <textarea
                  required
                  rows={5}
                  value={form.message}
                  onChange={(e) => update('message', e.target.value)}
                  placeholder="Your message..."
                  className="w-full rounded-xl border border-slate-200 dark:border-white/10 bg-white/70 dark:bg-white/5 px-4 py-3 outline-none focus:ring-2 focus:ring-royal-500 resize-none"
                />
                <div className="flex flex-col sm:flex-row gap-3">
                  <button type="submit" disabled={sending} className="btn-neon flex-1 disabled:opacity-60">
                    <Send className="h-4 w-4" /> {sending ? 'Sending…' : 'Send Message'}
                  </button>
                  <a
                    href={`https://wa.me/${SITE.whatsappRaw}`}
                    target="_blank"
                    rel="noreferrer"
                    className="inline-flex items-center justify-center gap-2 rounded-full px-7 py-3 font-semibold bg-green-500 text-white hover:bg-green-600 transition-colors"
                  >
                    <MessageCircle className="h-4 w-4" /> WhatsApp
                  </a>
                </div>
              </form>
            )}
          </div>

          {/* Map */}
          <div className="glass rounded-3xl overflow-hidden min-h-[420px]">
            <iframe
              title="MA Turf Park Location"
              src={SITE.mapEmbed}
              className="w-full h-full min-h-[420px] border-0"
              loading="lazy"
              referrerPolicy="no-referrer-when-downgrade"
              allowFullScreen
            />
          </div>
        </div>
      </div>
    </div>
  )
}
