import { apiFetch } from '../lib/api.js'

// All user-auth endpoints are public (no bearer required). See USER_AUTHENTICATION.md.

export const register = (payload) =>
  apiFetch('/auth/register', { method: 'POST', body: payload })

export const verifyOtp = (mobile, otp) =>
  apiFetch('/auth/verify-otp', { method: 'POST', body: { mobile, otp } })

export const resendOtp = (mobile, purpose) =>
  apiFetch('/auth/resend-otp', { method: 'POST', body: { mobile, purpose } })

export const login = (mobile, password) =>
  apiFetch('/auth/login', { method: 'POST', body: { mobile, password } })

export const forgotPassword = (mobile) =>
  apiFetch('/auth/forgot-password', { method: 'POST', body: { mobile } })

export const resetPassword = (payload) =>
  apiFetch('/auth/reset-password', { method: 'POST', body: payload })
