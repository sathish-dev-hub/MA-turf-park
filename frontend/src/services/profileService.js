import { apiFetch, apiUpload } from '../lib/api.js'

// Customer self-service profile (JWT-secured under /user/**). The user token is
// passed explicitly (separate from the admin token used by apiFetch's `auth`).

export const getProfile = (token) => apiFetch('/user/profile', { token })

export const updateProfile = (token, payload) =>
  apiFetch('/user/profile', { method: 'PUT', token, body: payload })

export const uploadProfileImage = (token, file) => {
  const form = new FormData()
  form.append('file', file)
  return apiUpload('/user/profile/image', form, { token })
}

export const changeMobileSendOtp = (token, newMobile) =>
  apiFetch('/user/change-mobile/send-otp', { method: 'POST', token, body: { newMobile } })

export const changeMobileVerifyOtp = (token, newMobile, otp) =>
  apiFetch('/user/change-mobile/verify-otp', { method: 'POST', token, body: { newMobile, otp } })
