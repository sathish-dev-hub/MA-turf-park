import { Routes, Route, Navigate, useLocation } from 'react-router-dom'
import { useEffect } from 'react'
import Navbar from './components/Navbar.jsx'
import Footer from './components/Footer.jsx'
import WhatsAppButton from './components/WhatsAppButton.jsx'
import ScrollToTop from './components/ScrollToTop.jsx'
import Home from './pages/Home.jsx'
import TurfDetail from './pages/TurfDetail.jsx'
import Booking from './pages/Booking.jsx'
import Gallery from './pages/Gallery.jsx'
import EventDetails from './pages/EventDetails.jsx'
import Contact from './pages/Contact.jsx'
import Auth from './pages/Auth.jsx'
import Profile from './pages/Profile.jsx'
import Dashboard from './pages/Dashboard.jsx'
import MyBookings from './pages/MyBookings.jsx'
import NotFound from './pages/NotFound.jsx'
import RequireAuth from './components/RequireAuth.jsx'
import RequireAdmin from './components/RequireAdmin.jsx'
import AdminLayout from './components/admin/AdminLayout.jsx'
import { AdminLoginRoute } from './pages/admin/AdminLogin.jsx'
import AdminDashboard from './pages/admin/Dashboard.jsx'
import AdminBookings from './pages/admin/Bookings.jsx'
import AdminBlockSlots from './pages/admin/BlockSlots.jsx'
import AdminTournaments from './pages/admin/Tournaments.jsx'
import AdminGallery from './pages/admin/GalleryAdmin.jsx'
import AdminNotifications from './pages/admin/Notifications.jsx'
import AdminUsers from './pages/admin/Users.jsx'
import AdminSettings from './pages/admin/Settings.jsx'

export default function App() {
  const location = useLocation()
  const isAdminArea = location.pathname.startsWith('/admin')

  useEffect(() => {
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }, [location.pathname])

  // The admin panel has its own full-screen shell (sidebar + header) and must
  // NOT render the public Navbar/Footer/WhatsApp chrome.
  if (isAdminArea) {
    return (
      <>
        <ScrollToTop />
        <Routes location={location}>
          <Route path="/admin/login" element={<AdminLoginRoute />} />
          <Route
            path="/admin"
            element={
              <RequireAdmin>
                <AdminLayout />
              </RequireAdmin>
            }
          >
            <Route index element={<Navigate to="/admin/dashboard" replace />} />
            <Route path="dashboard" element={<AdminDashboard />} />
            <Route path="bookings" element={<AdminBookings />} />
            <Route path="block-slots" element={<AdminBlockSlots />} />
            <Route path="tournaments" element={<AdminTournaments />} />
            <Route path="gallery" element={<AdminGallery />} />
            <Route path="notifications" element={<AdminNotifications />} />
            <Route path="users" element={<AdminUsers />} />
            <Route path="settings" element={<AdminSettings />} />
          </Route>
          <Route path="*" element={<NotFound />} />
        </Routes>
      </>
    )
  }

  return (
    <div className="min-h-screen flex flex-col">
      <ScrollToTop />
      <Navbar />
      <main key={location.pathname} className="flex-1 page-enter">
        <Routes location={location}>
          <Route path="/" element={<Home />} />
          <Route path="/turf/:slug" element={<TurfDetail />} />
          <Route
            path="/booking"
            element={
              <RequireAuth>
                <Booking />
              </RequireAuth>
            }
          />
          <Route path="/gallery" element={<Gallery />} />
          <Route path="/events/:id" element={<EventDetails />} />
          <Route path="/contact" element={<Contact />} />
          <Route path="/login" element={<Auth initialView="login" />} />
          <Route path="/register" element={<Auth initialView="register" />} />
          <Route path="/verify-otp" element={<Auth initialView="verify" />} />
          <Route path="/forgot-password" element={<Auth initialView="forgot" />} />
          <Route path="/profile" element={<Profile />} />
          <Route
            path="/dashboard"
            element={
              <RequireAuth>
                <Dashboard />
              </RequireAuth>
            }
          />
          <Route
            path="/my-bookings"
            element={
              <RequireAuth>
                <MyBookings mode="upcoming" />
              </RequireAuth>
            }
          />
          <Route
            path="/booking-history"
            element={
              <RequireAuth>
                <MyBookings mode="history" />
              </RequireAuth>
            }
          />
          <Route path="*" element={<NotFound />} />
        </Routes>
      </main>
      <Footer />
      <WhatsAppButton />
    </div>
  )
}
