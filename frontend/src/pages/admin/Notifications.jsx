import { useCallback, useEffect, useState } from 'react'
import { Send, Bell } from 'lucide-react'
import { listNotifications, broadcastNotification } from '../../services/adminService.js'
import { useToast } from '../../context/ToastContext.jsx'
import { useAdminUI } from '../../components/admin/AdminLayout.jsx'
import { Field, Textarea } from '../../components/ui/Field.jsx'
import Table from '../../components/ui/Table.jsx'
import Badge from '../../components/ui/Badge.jsx'
import Pagination from '../../components/ui/Pagination.jsx'

const STATUS_TONE = { SENT: 'green', PENDING: 'amber', FAILED: 'red' }

export default function Notifications() {
  const toast = useToast()
  const { refreshToken } = useAdminUI()
  const [logs, setLogs] = useState([])
  const [loading, setLoading] = useState(true)
  const [message, setMessage] = useState('')
  const [sending, setSending] = useState(false)
  const [page, setPage] = useState(0)
  const [size, setSize] = useState(10)
  const [pageInfo, setPageInfo] = useState({ totalElements: 0, totalPages: 0 })

  // Server-side pagination: the backend already returns a PagedResponse, so
  // `logs` holds only the requested page.
  const load = useCallback(async () => {
    setLoading(true)
    try {
      const res = await listNotifications(page, size)
      setLogs(res?.content || [])
      setPageInfo({ totalElements: res?.totalElements ?? 0, totalPages: res?.totalPages ?? 0 })
    } catch (err) {
      toast.error(err?.message || 'Could not load notifications')
    } finally {
      setLoading(false)
    }
  }, [toast, page, size])

  useEffect(() => {
    load()
  }, [load, refreshToken])

  const changeSize = (value) => {
    setSize(value)
    setPage(0)
  }

  const send = async (e) => {
    e.preventDefault()
    if (!message.trim()) return
    setSending(true)
    try {
      const res = await broadcastNotification(message.trim())
      toast.success(res?.message || 'Broadcast sent')
      setMessage('')
      // Jump to the first page so the freshly-sent messages are visible.
      if (page === 0) load()
      else setPage(0)
    } catch (err) {
      toast.error(err?.message || 'Could not send broadcast')
    } finally {
      setSending(false)
    }
  }

  const columns = [
    { key: 'createdAt', header: 'When', className: 'whitespace-nowrap text-xs', render: (n) => new Date(n.createdAt).toLocaleString('en-IN') },
    { key: 'recipient', header: 'Recipient' },
    { key: 'channel', header: 'Channel', render: (n) => <Badge tone="royal">{n.channel}</Badge> },
    { key: 'messageBody', header: 'Message', className: 'max-w-[360px]', render: (n) => <span className="line-clamp-2 text-xs">{n.messageBody}</span> },
    { key: 'status', header: 'Status', render: (n) => <Badge tone={STATUS_TONE[n.status] || 'slate'}>{n.status}</Badge> },
  ]

  return (
    <div className="space-y-6">
      <div>
        <h2 className="font-display text-2xl font-bold">Notifications</h2>
        <p className="text-sm text-slate-500 dark:text-slate-400">Broadcast a WhatsApp message to all verified customers and review the send log.</p>
      </div>

      <div className="glass rounded-3xl p-6">
        <div className="mb-4 flex items-center gap-2">
          <Bell className="h-5 w-5 text-royal-600 dark:text-sky-accent" />
          <h3 className="font-semibold">Send Broadcast</h3>
        </div>
        <form onSubmit={send} className="space-y-4">
          <Field label="Message" hint="Sent to every active, mobile-verified customer.">
            <Textarea rows={3} value={message} maxLength={1000} onChange={(e) => setMessage(e.target.value)} placeholder="e.g. Football Championship registration is now open!" />
          </Field>
          <button type="submit" disabled={sending || !message.trim()} className="btn-neon py-2.5 px-6 text-sm disabled:opacity-60">
            <Send className="h-4 w-4" /> {sending ? 'Sending...' : 'Send Broadcast'}
          </button>
        </form>
      </div>

      <div className="glass rounded-3xl p-6">
        <h3 className="mb-4 font-semibold">Recent Notifications ({pageInfo.totalElements} total)</h3>
        <Table columns={columns} rows={loading ? [] : logs} empty={loading ? 'Loading...' : 'No notifications yet.'} minWidth="min-w-[720px]" />
        <Pagination
          page={page}
          size={size}
          totalPages={pageInfo.totalPages}
          onPageChange={setPage}
          onSizeChange={changeSize}
        />
      </div>
    </div>
  )
}
