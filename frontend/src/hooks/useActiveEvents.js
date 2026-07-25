import { useEffect, useState } from 'react'
import { getActiveEvents } from '../services/eventService.js'

// Fetches published + in-window events once. Shared by Home, Hero and Booking
// to drive banners, announcements and booking notices.
export default function useActiveEvents() {
  const [events, setEvents] = useState([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let active = true
    getActiveEvents()
      .then((data) => {
        if (active) setEvents(Array.isArray(data) ? data : [])
      })
      .catch(() => {
        if (active) setEvents([])
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [])

  const at = (location) => events.filter((e) => (e.displayLocations || []).includes(location))

  return { events, loading, at }
}
