import { MessageCircle } from 'lucide-react'
import { SITE } from '../data/site'

export default function WhatsAppButton() {
  const href = `https://wa.me/${SITE.whatsappRaw}?text=${encodeURIComponent(
    'Hello, I would like to know more about MA Turf Park.',
  )}`

  return (
    <a
      href={href}
      target="_blank"
      rel="noreferrer"
      aria-label="Chat on WhatsApp"
      className="fixed bottom-6 right-6 z-50 group"
    >
      <span className="absolute inset-0 rounded-full bg-green-500 animate-ping opacity-40" />
      <span className="relative flex h-14 w-14 items-center justify-center rounded-full bg-green-500 text-white shadow-lg shadow-green-500/40 transition-transform duration-300 group-hover:scale-110">
        <MessageCircle className="h-7 w-7" />
      </span>
    </a>
  )
}
