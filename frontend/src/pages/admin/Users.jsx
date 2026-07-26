import { useCallback, useEffect, useState } from 'react'
import { CheckCircle2, XCircle, ShieldCheck, ShieldOff } from 'lucide-react'
import { listUsers, setUserActive } from '../../services/adminService.js'
import { useToast } from '../../context/ToastContext.jsx'
import { useAdminUI } from '../../components/admin/AdminLayout.jsx'
import Table from '../../components/ui/Table.jsx'
import Badge from '../../components/ui/Badge.jsx'
import Pagination from '../../components/ui/Pagination.jsx'

export default function Users() {
  const toast = useToast()
  const { refreshToken } = useAdminUI()
  const [users, setUsers] = useState([])
  const [loading, setLoading] = useState(true)
  const [page, setPage] = useState(0)
  const [size, setSize] = useState(10)
  const [pageInfo, setPageInfo] = useState({ totalElements: 0, totalPages: 0 })

  // Server-side pagination: the backend returns a PagedResponse, so `users`
  // holds only the requested page.
  const load = useCallback(async () => {
    setLoading(true)
    try {
      const res = await listUsers(page, size)
      setUsers(res?.content || [])
      setPageInfo({ totalElements: res?.totalElements ?? 0, totalPages: res?.totalPages ?? 0 })
    } catch (err) {
      toast.error(err?.message || 'Could not load users')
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

  const toggle = async (u) => {
    try {
      await setUserActive(u.id, !u.active)
      toast.success(u.active ? 'User deactivated' : 'User activated')
      load()
    } catch (err) {
      toast.error(err?.message || 'Could not update user')
    }
  }

  const columns = [
    {
      key: 'fullName',
      header: 'Customer',
      render: (u) => (
        <div>
          <p className="font-medium">{u.fullName}</p>
          <p className="text-xs text-slate-400">{u.mobileNumber}</p>
        </div>
      ),
    },
    { key: 'email', header: 'Email', render: (u) => u.email || '\u2014' },
    {
      key: 'mobileVerified',
      header: 'Verified',
      render: (u) => (u.mobileVerified ? <Badge tone="green" icon={CheckCircle2}>Verified</Badge> : <Badge tone="amber">Pending</Badge>),
    },
    {
      key: 'active',
      header: 'Status',
      render: (u) => (u.active ? <Badge tone="green">Active</Badge> : <Badge tone="red" icon={XCircle}>Disabled</Badge>),
    },
    { key: 'createdAt', header: 'Joined', className: 'whitespace-nowrap text-xs', render: (u) => (u.createdAt ? new Date(u.createdAt).toLocaleDateString('en-IN') : '\u2014') },
    {
      key: 'actions',
      header: 'Actions',
      headerClassName: 'text-right',
      render: (u) => (
        <div className="flex items-center justify-end">
          <button
            onClick={() => toggle(u)}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-medium transition-colors ${
              u.active ? 'text-red-500 hover:bg-red-500/10' : 'text-green-600 hover:bg-green-500/10'
            }`}
          >
            {u.active ? <ShieldOff className="h-4 w-4" /> : <ShieldCheck className="h-4 w-4" />}
            {u.active ? 'Deactivate' : 'Activate'}
          </button>
        </div>
      ),
    },
  ]

  return (
    <div className="space-y-6">
      <div>
        <h2 className="font-display text-2xl font-bold">Users</h2>
        <p className="text-sm text-slate-500 dark:text-slate-400">Registered customers. Deactivate to block sign-in.</p>
      </div>
      <div className="glass rounded-3xl p-6">
        <h3 className="mb-4 font-semibold">All Users ({pageInfo.totalElements} total)</h3>
        <Table columns={columns} rows={loading ? [] : users} empty={loading ? 'Loading...' : 'No users yet.'} />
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
