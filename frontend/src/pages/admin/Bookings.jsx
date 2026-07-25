import { useEffect, useState } from 'react'
import { CheckCircle2, XCircle, Ban, Hourglass, Trash2 } from 'lucide-react'
import { useBookings } from '../../context/BookingContext.jsx'
import { useToast } from '../../context/ToastContext.jsx'
import { useAdminUI } from '../../components/admin/AdminLayout.jsx'
import { ApiError } from '../../lib/api.js'
import { turfs, getTurfById, slotRangeLabel } from '../../data/turfs'
import Table from '../../components/ui/Table.jsx'
import Badge from '../../components/ui/Badge.jsx'

const STATUS_TONE = { Confirmed: 'green', Pending: 'amber', Rejected: 'orange', Cancelled: 'red' }
const STATUS_ICON = { Confirmed: CheckCircle2, Pending: Hourglass, Rejected: Ban, Cancelled: XCircle }

export default function Bookings() {
  const { bookings, loadAdminData, updateStatus, removeBooking } = useBookings()
  const { refreshToken } = useAdminUI()
  const toast = useToast()
  const [turfFilter, setTurfFilter] = useState('all')
  const [statusFilter, setStatusFilter] = useState('all')

  useEffect(() => {
    loadAdminData()
  }, [loadAdminData, refreshToken])

  const filtered = bookings.filter(
    (b) => (turfFilter === 'all' || b.turfId === turfFilter) && (statusFilter === 'all' || b.status === statusFilter),
  )

  const handleStatus = async (id, value) => {
    try {
      await updateStatus(id, value)
      loadAdminData()
      toast.success(`Booking ${value.toLowerCase()}`)
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not update status')
    }
  }

  const handleRemove = async (id) => {
    try {
      await removeBooking(id)
      loadAdminData()
      toast.success('Booking deleted')
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not delete booking')
    }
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
        <Badge tone={STATUS_TONE[b.status] || 'slate'} icon={STATUS_ICON[b.status] || Hourglass}>
          {b.status}
        </Badge>
      ),
    },
    {
      key: 'actions',
      header: 'Actions',
      headerClassName: 'text-right',
      render: (b) => (
        <div className="flex items-center justify-end gap-1.5">
          <IconBtn title="Confirm" onClick={() => handleStatus(b.id, 'Confirmed')} className="text-green-500 hover:bg-green-500/10">
            <CheckCircle2 className="h-4 w-4" />
          </IconBtn>
          <IconBtn title="Reject" onClick={() => handleStatus(b.id, 'Rejected')} className="text-orange-500 hover:bg-orange-500/10">
            <Ban className="h-4 w-4" />
          </IconBtn>
          <IconBtn title="Cancel" onClick={() => handleStatus(b.id, 'Cancelled')} className="text-amber-500 hover:bg-amber-500/10">
            <XCircle className="h-4 w-4" />
          </IconBtn>
          <IconBtn title="Delete" onClick={() => handleRemove(b.id)} className="text-red-500 hover:bg-red-500/10">
            <Trash2 className="h-4 w-4" />
          </IconBtn>
        </div>
      ),
    },
  ]

  return (
    <div className="glass rounded-3xl p-6">
      <div className="mb-5 flex flex-wrap items-center justify-between gap-4">
        <h3 className="font-semibold">All Bookings ({filtered.length})</h3>
        <div className="flex flex-wrap gap-3">
          <select
            value={turfFilter}
            onChange={(e) => setTurfFilter(e.target.value)}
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
            onChange={(e) => setStatusFilter(e.target.value)}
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
      <Table columns={columns} rows={filtered} empty="No bookings match the filters." />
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
