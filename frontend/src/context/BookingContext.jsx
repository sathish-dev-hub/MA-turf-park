import { createContext, useContext, useState, useCallback } from 'react'
import { TIME_SLOTS } from '../data/turfs.js'
import { getToken, setToken, ApiError } from '../lib/api.js'
import * as bookingService from '../services/bookingService.js'
import * as adminService from '../services/adminService.js'

const BookingContext = createContext(null)

// Backend slot index: TIME_SLOTS[0] = '06:00 AM' = index 0 … index 15 = '09:00 PM'.
export const timeToSlotIndex = (time) => TIME_SLOTS.indexOf(time)

const pascal = (status) =>
  status ? status.charAt(0) + status.slice(1).toLowerCase() : status

const toDisplayBooking = (b) => ({
  id: b.id,
  code: b.bookingCode,
  name: b.customerName,
  mobile: b.customerMobile,
  turfId: b.turfId,
  date: b.date,
  time: b.time,
  hours: b.hours,
  status: pascal(b.status),
  amount: b.totalAmount,
  rejectReason: b.rejectReason || null,
})

const normalizeStats = (s) =>
  s && {
    total: s.totalBookings,
    confirmed: s.confirmed,
    pending: s.pending,
    cancelled: s.cancelled,
    todayRevenue: s.todayRevenue,
    availableSlots: s.todayOpenSlots,
    confirmedPercent: s.confirmedPercent,
    weeklyRevenue: s.weeklyRevenue,
  }

export function BookingProvider({ children }) {
  const [adminToken, setAdminToken] = useState(() => getToken())
  const [adminUser, setAdminUser] = useState(null)

  const [bookings, setBookings] = useState([])
  const [bookingsPage, setBookingsPage] = useState({ page: 0, size: 0, totalElements: 0, totalPages: 0 })
  const [stats, setStats] = useState(null)
  const [adminLoading, setAdminLoading] = useState(false)
  const [adminError, setAdminError] = useState(null)

  const isAdmin = !!adminToken

  const logout = useCallback(() => {
    setToken(null)
    setAdminToken(null)
    setAdminUser(null)
    setBookings([])
    setBookingsPage({ page: 0, size: 0, totalElements: 0, totalPages: 0 })
    setStats(null)
  }, [])

  const login = useCallback(async (username, password) => {
    const res = await adminService.login(username, password)
    setToken(res.accessToken)
    setAdminToken(res.accessToken)
    setAdminUser(res.user)
    return res
  }, [])

  const loadAdminData = useCallback(
    async (filters = {}) => {
      setAdminLoading(true)
      setAdminError(null)
      try {
        const [page, rawStats] = await Promise.all([
          adminService.listBookings(filters),
          adminService.getStats(),
        ])
        setBookings((page?.content || []).map(toDisplayBooking))
        setBookingsPage({
          page: page?.page ?? 0,
          size: page?.size ?? 0,
          totalElements: page?.totalElements ?? 0,
          totalPages: page?.totalPages ?? 0,
        })
        setStats(normalizeStats(rawStats))
      } catch (err) {
        if (err instanceof ApiError && err.status === 401) {
          logout()
        }
        setAdminError(err.message || 'Failed to load dashboard data')
      } finally {
        setAdminLoading(false)
      }
    },
    [logout],
  )

  const updateStatus = useCallback(async (id, displayStatus, reason) => {
    const enumStatus = String(displayStatus).toUpperCase()
    const updated = await adminService.updateBookingStatus(id, enumStatus, reason || undefined)
    setBookings((prev) => prev.map((b) => (b.id === id ? toDisplayBooking(updated) : b)))
    return updated
  }, [])

  const removeBooking = useCallback(async (id) => {
    await adminService.deleteBooking(id)
    setBookings((prev) => prev.filter((b) => b.id !== id))
  }, [])

  // Public booking flow ------------------------------------------------------

  const fetchAvailability = useCallback(
    (turfSlug, dateISO) => bookingService.getAvailability(turfSlug, dateISO),
    [],
  )

  const createBooking = useCallback((payload) => bookingService.createBooking(payload), [])

  const value = {
    // auth
    isAdmin,
    adminUser,
    adminToken,
    login,
    logout,
    // admin data
    bookings,
    bookingsPage,
    stats,
    adminLoading,
    adminError,
    loadAdminData,
    updateStatus,
    removeBooking,
    // public
    fetchAvailability,
    createBooking,
  }

  return <BookingContext.Provider value={value}>{children}</BookingContext.Provider>
}

export function useBookings() {
  const ctx = useContext(BookingContext)
  if (!ctx) throw new Error('useBookings must be used within BookingProvider')
  return ctx
}
