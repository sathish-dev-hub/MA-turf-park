// Mock turf catalogue. In production this would come from a backend API.

// Pricing is the same across all turfs (football & cricket): per the arena.
export const PRICE_WEEKDAY = 800
export const PRICE_WEEKEND = 1000

// Hourly slots are stored by their START time. The arena is open 6 AM – 10 PM,
// so the last bookable game starts at 9 PM and ends at 10 PM.
export const TIME_SLOTS = [
  '06:00 AM', '07:00 AM', '08:00 AM', '09:00 AM', '10:00 AM',
  '11:00 AM', '12:00 PM', '01:00 PM', '02:00 PM', '03:00 PM',
  '04:00 PM', '05:00 PM', '06:00 PM', '07:00 PM', '08:00 PM',
  '09:00 PM',
]

// Maximum hours a single booking can span.
export const MAX_BOOKING_HOURS = 4

// Adds N whole hours to a start time string, e.g. addHours('09:00 PM', 1) -> '10:00 PM'.
export function addHours(start, n) {
  const [time, mer] = start.split(' ')
  let [h] = time.split(':').map(Number)
  let hour24 = mer === 'PM' ? (h % 12) + 12 : h % 12
  hour24 = (hour24 + n) % 24
  const newMer = hour24 >= 12 ? 'PM' : 'AM'
  let h12 = hour24 % 12
  if (h12 === 0) h12 = 12
  return `${String(h12).padStart(2, '0')}:00 ${newMer}`
}

// Given a start time like '06:00 AM' returns the +1 hour end time '07:00 AM'.
export const slotEndTime = (start) => addHours(start, 1)

// Display label for a single slot, e.g. '06:00 AM – 07:00 AM'.
export const slotLabel = (start) => `${start} – ${slotEndTime(start)}`

// Display label spanning `hours`, e.g. slotRangeLabel('07:00 PM', 2) -> '07:00 PM – 09:00 PM'.
export const slotRangeLabel = (start, hours = 1) => `${start} – ${addHours(start, hours)}`

// The consecutive hour-slots a booking occupies (start time + duration).
export function occupiedSlots(start, hours = 1) {
  const i = TIME_SLOTS.indexOf(start)
  if (i === -1) return []
  return TIME_SLOTS.slice(i, i + hours)
}

// Start times where `hours` consecutive slots fit and none of them are booked.
export function availableStarts(bookedSlots, hours = 1) {
  const booked = new Set(bookedSlots)
  const result = []
  for (let i = 0; i + hours <= TIME_SLOTS.length; i += 1) {
    const block = TIME_SLOTS.slice(i, i + hours)
    if (block.every((s) => !booked.has(s))) result.push(TIME_SLOTS[i])
  }
  return result
}

// Weekend = Saturday or Sunday.
export function isWeekend(dateISO) {
  if (!dateISO) return false
  const day = new Date(dateISO + 'T00:00:00').getDay()
  return day === 0 || day === 6
}

// Price for a given date (same rate for every turf).
export const priceForDate = (dateISO) => (isWeekend(dateISO) ? PRICE_WEEKEND : PRICE_WEEKDAY)

export const turfs = [
  {
    id: 'football-5s',
    slug: 'football-5s',
    name: 'Football 5s Arena',
    sport: 'Football',
    tagline: '5-a-side high-energy pitch',
    price: PRICE_WEEKDAY,
    priceWeekday: PRICE_WEEKDAY,
    priceWeekend: PRICE_WEEKEND,
    rating: 4.8,
    reviews: 214,
    capacity: '10 players',
    size: '30m x 20m',
    surface: 'FIFA-grade artificial turf',
    description:
      'Our flagship 5-a-side pitch built for fast-paced, technical football. Premium shock-pad turf, professional flood lights and crisp white markings make it the perfect arena for evening matches and weekend leagues.',
    hero: '/images/football-night.png',
    gallery: [
      '/images/football-night.png',
      '/images/football-day.png',
      '/images/seating-area.png',
      '/images/arena-day.png',
    ],
    highlights: ['Shock-pad turf', 'LED flood lights', 'Match-day markings', 'Free water'],
    accent: 'from-emerald-500/30 to-emerald-900/10',
  },
  {
    id: 'football-7s',
    slug: 'football-7s',
    name: 'Football 7s Arena',
    sport: 'Football',
    tagline: '7-a-side full tactical pitch',
    price: PRICE_WEEKDAY,
    priceWeekday: PRICE_WEEKDAY,
    priceWeekend: PRICE_WEEKEND,
    rating: 4.9,
    reviews: 168,
    capacity: '14 players',
    size: '45m x 30m',
    surface: 'Pro-roll 50mm turf',
    description:
      'A larger 7-a-side battleground for tournament-grade matches. Extra width and length let you play a proper tactical game with full-size goals, dugouts and stadium-style flood lighting.',
    hero: '/images/football-day.png',
    gallery: [
      '/images/football-day.png',
      '/images/football-night.png',
      '/images/arena-day.png',
      '/images/seating-area.png',
    ],
    highlights: ['Full-size goals', 'Stadium lights', 'Dugout seating', 'Tournament ready'],
    accent: 'from-teal-500/30 to-emerald-900/10',
  },
  {
    id: 'cricket-box',
    slug: 'cricket-box',
    name: 'Cricket Box Arena',
    sport: 'Cricket',
    tagline: 'Enclosed box cricket turf',
    price: PRICE_WEEKDAY,
    priceWeekday: PRICE_WEEKDAY,
    priceWeekend: PRICE_WEEKEND,
    rating: 4.7,
    reviews: 192,
    capacity: '12 players',
    size: '35m x 22m',
    surface: 'Astro-turf with cricket matting',
    description:
      'A fully netted box cricket arena designed for explosive tape-ball and leather-ball games. High boundary nets, a true-bounce matting wicket and bright lights make every over a thriller.',
    hero: '/images/cricket-night.png',
    gallery: [
      '/images/cricket-night.png',
      '/images/cricket-ball.png',
      '/images/arena-day.png',
      '/images/seating-area.png',
    ],
    highlights: ['Box netting', 'True-bounce wicket', 'Night lights', 'Spectator deck'],
    accent: 'from-lime-500/30 to-emerald-900/10',
  },
]

export const getTurfBySlug = (slug) => turfs.find((t) => t.slug === slug)
export const getTurfById = (id) => turfs.find((t) => t.id === id)

// Some slots are pre-marked as booked for demo realism (per turf).
export const BOOKED_DEMO_SLOTS = {
  'football-5s': ['07:00 AM', '06:00 PM', '08:00 PM'],
  'football-7s': ['09:00 AM', '07:00 PM'],
  'cricket-box': ['10:00 AM', '05:00 PM', '09:00 PM'],
}
