import { apiFetch } from '../lib/api.js'

// GET /turfs/{slug}/availability?date=YYYY-MM-DD
export const getAvailability = (turfSlug, dateISO) =>
  apiFetch(`/turfs/${encodeURIComponent(turfSlug)}/availability?date=${dateISO}`)

// POST /bookings
// payload: { turfId, date, startSlotIndex, hours, name, mobile }
export const createBooking = (payload) =>
  apiFetch('/bookings', { method: 'POST', body: payload })

// GET /bookings/{code}
export const getBookingByCode = (code) =>
  apiFetch(`/bookings/${encodeURIComponent(code)}`)

// GET /user/bookings — the authenticated customer's bookings (live status).
export const getMyBookings = (token) =>
  apiFetch('/user/bookings', { token })

// POST /user/bookings/{code}/cancel — customer self-cancel (>2h before start).
export const cancelMyBooking = (token, code) =>
  apiFetch(`/user/bookings/${encodeURIComponent(code)}/cancel`, { method: 'POST', token })
