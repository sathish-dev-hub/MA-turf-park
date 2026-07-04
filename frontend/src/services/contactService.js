import { apiFetch } from '../lib/api.js'

// POST /contact
// payload: { name, mobile?, email?, message }
export const submitContact = (payload) =>
  apiFetch('/contact', { method: 'POST', body: payload })
