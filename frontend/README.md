# MA Turf Park — Turf Booking Website (Demo)

A modern, mobile-responsive turf booking website for MA Turf Park with 3 turfs.
Built as a client-ready demo with a premium football/cricket theme (dark green, black & white).
Uses the real MA Turf Park photographs (in `public/images/`).

## Features

- **Home** — Cinematic hero, welcome section, facilities (Flood Lights, Parking, Drinking Water, Washroom, Seating Area) and 3 turf cards with prices.
- **Turf pages** — Separate detail page per turf with image gallery, specs, hourly slots with start–end times (6 AM – 10 PM) and a Book Now button. Turfs: Football 5s Arena, Football 7s Arena, Cricket Box Arena.
- **Pricing** — Same for football & cricket: **₹800/hour on weekdays, ₹1000/hour on weekends.**
- **Booking** — Name, mobile, date picker (open **only up to 1 week ahead**), 1-hour time slot, turf selection. Already-booked slots are blocked so they can't be double-booked. On confirm it **redirects to WhatsApp** with a pre-filled message (no payment integration, per demo).
- **Admin Dashboard** — View all bookings, filter by turf/status, search, update status (Pending / Confirmed / Cancelled) and statistics cards (Total Bookings, Today's Revenue, Available Slots).
- **Gallery & Contact** pages with lightbox and WhatsApp chat.

Bookings are persisted in `localStorage`, so anything created on the booking page instantly appears in the admin dashboard.

## Tech Stack

- React 18 + Vite
- Tailwind CSS
- React Router
- Lucide React icons
- Mock JSON data (no backend required)

## Getting Started

```bash
npm install
npm run dev
```

Then open the URL printed in the terminal (default http://localhost:5173).

### Build for production

```bash
npm run build
npm run preview
```

## Configuration

- WhatsApp number lives in `src/lib/whatsapp.js` (`ARENA_WHATSAPP`).
- Turf catalogue, slots and demo-booked times live in `src/data/turfs.js`.
- Seeded admin bookings live in `src/context/BookingContext.jsx`.

## Notes

This is a front-end demo using MA Turf Park's own photos (in `public/images/`). Update the
WhatsApp number, images and turf details as needed before going live.
