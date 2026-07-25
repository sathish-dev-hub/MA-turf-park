// Google reviews live under /api/public (not /api/v1), so derive the server
// origin from the configured API base and call the public endpoint directly.
const API_ORIGIN = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1').replace(/\/?api\/v1\/?$/, '')

export async function getGoogleReviews() {
  const res = await fetch(`${API_ORIGIN}/api/public/google-reviews`, { headers: { Accept: 'application/json' } })
  if (!res.ok) throw new Error(`Reviews request failed (${res.status})`)
  return res.json()
}
