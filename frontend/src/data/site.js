// Central brand + content for MA Turf Park. Mirrors THARASA's shared `site.js`
// structure so the shared components (Navbar, Footer, Hero, Contact, WhatsApp)
// consume the exact same shape — only the MA Turf content differs.

export const SITE = {
  name: 'MA TURF PARK',
  shortName: 'MA TURF',
  tagline: 'Play. Train. Win. Under the Lights.',
  rating: 4.8,
  phoneDisplay: '+91 95149 39993',
  phoneRaw: '919514939993',
  phoneAlt: '+91 99521 99993',
  // WhatsApp number that receives booking + enquiry notifications (digits only).
  whatsappRaw: '918524940394',
  email: 'play@maturfpark.in',
  hours: 'Every Day: 6:00 AM – 10:00 PM',
  location: 'Aalampatti, Madurai',
  address: {
    line1: '19A, Theni Road,',
    line2: 'Aalampatti,',
    line3: 'Madurai,',
    line4: 'Tamil Nadu - 625019',
  },
  // Google Maps embed for Aalampatti, Madurai.
  mapEmbed:
    'https://www.google.com/maps?q=Aalampatti,+Madurai,+Tamil+Nadu+625019&output=embed',
}

export const TESTIMONIALS = [
  {
    name: 'Karthik R',
    rating: 5,
    quote:
      'Best 7s football turf in Madurai. Flawless surface, bright floodlights and super easy WhatsApp booking.',
  },
  {
    name: 'Surya M',
    rating: 5,
    quote:
      'The box cricket arena is a blast — true bounce, solid nets and a great crowd. Our weekend go-to spot.',
  },
  {
    name: 'Deepika V',
    rating: 5,
    quote:
      'Clean facilities, ample parking and a friendly team. MA Turf Park feels premium end to end.',
  },
]

export const GALLERY = [
  '/images/signboard-night.png',
  '/images/football-night.png',
  '/images/cricket-night.png',
  '/images/arena-day.png',
  '/images/cricket-ball.png',
  '/images/football-day.png',
  '/images/seating-area.png',
]

export const HERO_SLIDES = [
  '/images/arena-day.png',
  '/images/football-night.png',
  '/images/cricket-night.png',
  '/images/football-day.png',
  '/images/signboard-night.png',
]
