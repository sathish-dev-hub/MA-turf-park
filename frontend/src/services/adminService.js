import { apiFetch, apiUpload } from '../lib/api.js'

// ---- Media (image upload) ---------------------------------------------------
export const uploadMedia = (file) => {
  const form = new FormData()
  form.append('file', file)
  return apiUpload('/admin/media', form, { auth: true })
}

export const deleteMedia = (id) => apiFetch(`/admin/media/${id}`, { method: 'DELETE', auth: true })

// ---- Events / tournaments ---------------------------------------------------
export const listEvents = () => apiFetch('/admin/events', { auth: true })
export const getEvent = (id) => apiFetch(`/admin/events/${id}`, { auth: true })
export const createEvent = (payload) => apiFetch('/admin/events', { method: 'POST', auth: true, body: payload })
export const updateEvent = (id, payload) => apiFetch(`/admin/events/${id}`, { method: 'PUT', auth: true, body: payload })
export const publishEvent = (id) => apiFetch(`/admin/events/${id}/publish`, { method: 'POST', auth: true })
export const unpublishEvent = (id) => apiFetch(`/admin/events/${id}/unpublish`, { method: 'POST', auth: true })
export const deleteEvent = (id) => apiFetch(`/admin/events/${id}`, { method: 'DELETE', auth: true })

// ---- Gallery ----------------------------------------------------------------
export const listGalleryImages = () => apiFetch('/admin/gallery', { auth: true })
export const addGalleryImage = (payload) => apiFetch('/admin/gallery', { method: 'POST', auth: true, body: payload })
export const deleteGalleryImage = (id) => apiFetch(`/admin/gallery/${id}`, { method: 'DELETE', auth: true })

// ---- Notifications ----------------------------------------------------------
export const listNotifications = (page = 0, size = 50) =>
  apiFetch(`/admin/notifications?page=${page}&size=${size}`, { auth: true })
export const broadcastNotification = (message) =>
  apiFetch('/admin/notifications/broadcast', { method: 'POST', auth: true, body: { message } })

// ---- Users ------------------------------------------------------------------
export const listUsers = () => apiFetch('/admin/users', { auth: true })
export const setUserActive = (id, active) =>
  apiFetch(`/admin/users/${id}/active?active=${active}`, { method: 'PATCH', auth: true })

// ---- Settings ---------------------------------------------------------------
export const getSettings = () => apiFetch('/admin/settings', { auth: true })
export const updateSettings = (payload) => apiFetch('/admin/settings', { method: 'PUT', auth: true, body: payload })

export const login = (username, password) =>
  apiFetch('/admin/auth/login', { method: 'POST', body: { username, password } })

export const getStats = () =>
  apiFetch('/admin/dashboard/stats', { auth: true })

export const listBookings = (params = {}) => {
  const query = new URLSearchParams()
  if (params.turfId && params.turfId !== 'all') query.set('turfId', params.turfId)
  if (params.status && params.status !== 'all') query.set('status', params.status)
  if (params.q) query.set('q', params.q)
  if (params.dateFrom) query.set('dateFrom', params.dateFrom)
  if (params.dateTo) query.set('dateTo', params.dateTo)
  query.set('page', params.page ?? 0)
  query.set('size', params.size ?? 200)
  return apiFetch(`/admin/bookings?${query.toString()}`, { auth: true })
}

export const updateBookingStatus = (id, status, reason) =>
  apiFetch(`/admin/bookings/${id}/status`, { method: 'PATCH', auth: true, body: { status, reason } })

export const deleteBooking = (id) =>
  apiFetch(`/admin/bookings/${id}`, { method: 'DELETE', auth: true })

export const listSlotBlocks = () =>
  apiFetch('/admin/slot-blocks', { auth: true })

export const createSlotBlock = (payload) =>
  apiFetch('/admin/slot-blocks', { method: 'POST', auth: true, body: payload })

export const releaseSlotBlock = (id) =>
  apiFetch(`/admin/slot-blocks/${id}`, { method: 'DELETE', auth: true })
