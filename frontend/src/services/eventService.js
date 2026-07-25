import { apiFetch } from '../lib/api.js'

// Public feed of currently-active (published + in display window) events.
export const getActiveEvents = () => apiFetch('/events/active')

// Public details for a single active event (404s if not published/in-window).
export const getEvent = (id) => apiFetch(`/events/${id}`)
