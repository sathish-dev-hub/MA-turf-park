import { Navigate, useLocation } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'

// Route guard: gates a page behind sign-in. Guests are sent to the auth screen
// with the originally requested location (incl. query string) preserved, so a
// successful login/registration returns them exactly where they were headed
// (e.g. the Book Now page they tapped).
export default function RequireAuth({ children }) {
  const { isAuthenticated } = useAuth()
  const location = useLocation()

  if (!isAuthenticated) {
    const from = `${location.pathname}${location.search}`
    return <Navigate to="/login" replace state={{ from }} />
  }

  return children
}
