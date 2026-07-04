// Number that receives booking notifications on WhatsApp.
// Indian number with country code (91), digits only.
export const ARENA_WHATSAPP = '918524940394'

export function buildWhatsAppUrl({ turfName, date, time, hours, amount, name, mobile }) {
  const hrs = hours ? `${hours} hour${hours > 1 ? 's' : ''}` : ''
  const message =
    `Hello, I want to book ${turfName} on ${date} from ${time}` +
    (hrs ? ` (${hrs})` : '') +
    `. Name: ${name}, Mobile: ${mobile}` +
    (amount ? `. Amount: ₹${amount}` : '') +
    `.`
  return `https://wa.me/${ARENA_WHATSAPP}?text=${encodeURIComponent(message)}`
}

export function formatDate(iso) {
  if (!iso) return ''
  try {
    return new Date(iso + 'T00:00:00').toLocaleDateString('en-IN', {
      weekday: 'short',
      day: 'numeric',
      month: 'short',
      year: 'numeric',
    })
  } catch {
    return iso
  }
}
