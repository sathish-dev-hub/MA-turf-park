import { Navigate, useLocation } from 'react-router-dom'
import { useBookings } from '../context/BookingContext.jsx'

// Route guard for the admin area. Without an active admin session the user is
// sent to the admin login; the intended path is preserved so we can return here.
export default function RequireAdmin({ children }) {
  const { isAdmin } = useBookings()
  const location = useLocation()

  if (!isAdmin) {
    return <Navigate to="/admin/login" replace state={{ from: location.pathname }} />
  }
  return children
}
