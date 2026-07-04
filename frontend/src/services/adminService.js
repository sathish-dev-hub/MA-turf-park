import { apiFetch } from '../lib/api.js'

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
