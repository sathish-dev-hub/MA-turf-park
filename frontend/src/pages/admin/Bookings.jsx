import { useCallback, useEffect, useState } from 'react'
import { CheckCircle2, XCircle, Ban, Hourglass } from 'lucide-react'
import { useBookings } from '../../context/BookingContext.jsx'
import { useToast } from '../../context/ToastContext.jsx'
import { useAdminUI } from '../../components/admin/AdminLayout.jsx'
import { ApiError } from '../../lib/api.js'
import { turfs, getTurfById, slotRangeLabel } from '../../data/turfs'
import Table from '../../components/ui/Table.jsx'
import Badge from '../../components/ui/Badge.jsx'
import Pagination from '../../components/ui/Pagination.jsx'
import RejectBookingModal from '../../components/admin/RejectBookingModal.jsx'

const STATUS_TONE = { Confirmed: 'green', Pending: 'amber', Rejected: 'orange', Cancelled: 'red' }
const STATUS_ICON = { Confirmed: CheckCircle2, Pending: Hourglass, Rejected: Ban, Cancelled: XCircle }

export default function Bookings() {
  const { bookings, bookingsPage, loadAdminData, updateStatus } = useBookings()
  const { refreshToken } = useAdminUI()
  const toast = useToast()
  const [turfFilter, setTurfFilter] = useState('all')
  const [statusFilter, setStatusFilter] = useState('all')
  const [page, setPage] = useState(0)
  const [size, setSize] = useState(10)
  const [rejectTarget, setRejectTarget] = useState(null)

  // Server-side pagination + filtering: the backend applies turf/status filters
  // and returns just the requested page, so `bookings` already holds this page.
  const load = useCallback(
    () =>
      loadAdminData({
        turfId: turfFilter,
        status: statusFilter === 'all' ? 'all' : statusFilter.toUpperCase(),
        page,
        size,
      }),
    [loadAdminData, turfFilter, statusFilter, page, size],
  )

  useEffect(() => {
    load()
  }, [load, refreshToken])

  // Any filter or page-size change collapses back to the first page.
  const changeTurf = (value) => {
    setTurfFilter(value)
    setPage(0)
  }
  const changeStatus = (value) => {
    setStatusFilter(value)
    setPage(0)
  }
  const changeSize = (value) => {
    setSize(Number(value))
    setPage(0)
  }

  const total = bookingsPage.totalElements
  const totalPages = bookingsPage.totalPages

  const handleStatus = async (id, value) => {
    try {
      await updateStatus(id, value)
      load()
      toast.success(`Booking ${value.toLowerCase()}`)
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not update status')
    }
  }

  // Rejection goes through the modal so the admin can attach an optional reason.
  const submitReject = async (reason) => {
    await updateStatus(rejectTarget.id, 'Rejected', reason)
    load()
    toast.success('Booking rejected')
  }

  const columns = [
    { key: 'code', header: 'ID', render: (b) => <span className="font-mono text-xs font-bold text-royal-600 dark:text-sky-accent">{b.code || b.id}</span> },
    {
      key: 'name',
      header: 'Customer',
      render: (b) => (
        <div>
          <p className="font-medium">{b.name}</p>
          <p className="text-xs text-slate-400">{b.mobile}</p>
        </div>
      ),
    },
    { key: 'turf', header: 'Turf', render: (b) => getTurfById(b.turfId)?.name || b.turfId },
    { key: 'date', header: 'Date', render: (b) => b.date },
    { key: 'time', header: 'Time', className: 'whitespace-nowrap', render: (b) => slotRangeLabel(b.time, b.hours || 1) },
    { key: 'amount', header: 'Amount', className: 'font-semibold', render: (b) => `\u20B9${Number(b.amount || 0).toLocaleString('en-IN')}` },
    {
      key: 'status',
      header: 'Status',
      render: (b) => (
        <div className="flex flex-col items-start gap-1">
          <Badge tone={STATUS_TONE[b.status] || 'slate'} icon={STATUS_ICON[b.status] || Hourglass}>
            {b.status}
          </Badge>
          {b.status === 'Rejected' && b.rejectReason && (
            <span title={b.rejectReason} className="max-w-[12rem] truncate text-xs text-slate-400">
              {b.rejectReason}
            </span>
          )}
        </div>
      ),
    },
    {
      key: 'actions',
      header: 'Actions',
      headerClassName: 'text-right',
      // Admins only confirm or reject a pending request; cancellation is a
      // customer-only action, so it is intentionally absent here.
      render: (b) => {
        const canDecide = b.status === 'Pending'
        if (!canDecide) return <span className="block text-right text-xs text-slate-400">&mdash;</span>
        return (
          <div className="flex items-center justify-end gap-1.5">
            <IconBtn title="Confirm" onClick={() => handleStatus(b.id, 'Confirmed')} className="text-green-500 hover:bg-green-500/10">
              <CheckCircle2 className="h-4 w-4" />
            </IconBtn>
            <IconBtn title="Reject" onClick={() => setRejectTarget(b)} className="text-orange-500 hover:bg-orange-500/10">
              <Ban className="h-4 w-4" />
            </IconBtn>
          </div>
        )
      },
    },
  ]

  return (
    <div className="glass rounded-3xl p-6">
      <div className="mb-5 flex flex-wrap items-center justify-between gap-4">
        <h3 className="font-semibold">All Bookings ({total} total)</h3>
        <div className="flex flex-wrap gap-3">
          <select
            value={turfFilter}
            onChange={(e) => changeTurf(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white/70 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-royal-500 dark:border-white/10 dark:bg-white/5"
          >
            <option value="all">All Turfs</option>
            {turfs.map((t) => (
              <option key={t.id} value={t.id}>
                {t.name}
              </option>
            ))}
          </select>
          <select
            value={statusFilter}
            onChange={(e) => changeStatus(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white/70 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-royal-500 dark:border-white/10 dark:bg-white/5"
          >
            <option value="all">All Status</option>
            <option value="Confirmed">Confirmed</option>
            <option value="Pending">Pending</option>
            <option value="Rejected">Rejected</option>
            <option value="Cancelled">Cancelled</option>
          </select>
        </div>
      </div>
      <Table columns={columns} rows={bookings} empty="No bookings match the filters." />

      <Pagination
        page={page}
        size={size}
        totalPages={totalPages}
        onPageChange={setPage}
        onSizeChange={changeSize}
      />

      <RejectBookingModal
        open={!!rejectTarget}
        booking={rejectTarget}
        onClose={() => setRejectTarget(null)}
        onSubmit={submitReject}
      />
    </div>
  )
}

function IconBtn({ children, onClick, title, className = '' }) {
  return (
    <button title={title} onClick={onClick} className={`grid h-8 w-8 place-items-center rounded-lg transition-colors ${className}`}>
      {children}
    </button>
  )
}
