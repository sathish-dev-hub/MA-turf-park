import { useCallback, useEffect, useState } from 'react'
import { useLocation } from 'react-router-dom'
import { Ban, Pencil, Unlock, Plus } from 'lucide-react'
import { listSlotBlocks, createSlotBlock, releaseSlotBlock } from '../../services/adminService.js'
import { useToast } from '../../context/ToastContext.jsx'
import { useAdminUI } from '../../components/admin/AdminLayout.jsx'
import { turfs, getTurfBySlug } from '../../data/turfs'
import Table from '../../components/ui/Table.jsx'
import Badge from '../../components/ui/Badge.jsx'
import BlockSlotModal from '../../components/admin/BlockSlotModal.jsx'

export default function BlockSlots() {
  const toast = useToast()
  const { refreshToken } = useAdminUI()
  const location = useLocation()
  const [blocks, setBlocks] = useState([])
  const [loading, setLoading] = useState(true)
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState(null)

  const load = useCallback(async () => {
    setLoading(true)
    try {
      setBlocks(await listSlotBlocks())
    } catch (err) {
      toast.error(err?.message || 'Could not load blocked slots')
    } finally {
      setLoading(false)
    }
  }, [toast])

  useEffect(() => {
    load()
  }, [load, refreshToken])

  // The header "Block Slot" action navigates here with state.openNew set.
  useEffect(() => {
    if (location.state?.openNew) {
      setEditing(null)
      setModalOpen(true)
    }
  }, [location.state])

  const handleSubmit = async (payload) => {
    if (editing) {
      // No update endpoint: release the old block and recreate it for the same turf.
      await releaseSlotBlock(editing.id)
      await createSlotBlock({ ...payload, turfId: editing.turfId })
      toast.success('Blocked slot updated')
    } else {
      // Blocking is arena-wide: create the block for every turf.
      await Promise.all(turfs.map((t) => createSlotBlock({ ...payload, turfId: t.id })))
      toast.success('Slot blocked')
    }
    load()
  }

  const handleUnblock = async (id) => {
    try {
      await releaseSlotBlock(id)
      toast.success('Slot unblocked')
      load()
    } catch (err) {
      toast.error(err?.message || 'Could not unblock')
    }
  }

  const openCreate = () => {
    setEditing(null)
    setModalOpen(true)
  }

  const openEdit = (block) => {
    setEditing(block)
    setModalOpen(true)
  }

  const columns = [
    { key: 'date', header: 'Date', render: (b) => b.date },
    { key: 'timeRange', header: 'Time', className: 'whitespace-nowrap', render: (b) => b.timeRange },
    { key: 'turf', header: 'Turf', render: (b) => getTurfBySlug(b.turfId)?.name || b.turfId },
    { key: 'reason', header: 'Reason', render: (b) => (b.reason === 'Other' ? b.customReason || 'Other' : b.reason) },
    { key: 'createdBy', header: 'Blocked By', render: (b) => (b.createdBy ? `Admin #${b.createdBy}` : '\u2014') },
    {
      key: 'status',
      header: 'Status',
      render: (b) => (b.active ? <Badge tone="red" icon={Ban}>Blocked</Badge> : <Badge tone="slate">Released</Badge>),
    },
    {
      key: 'actions',
      header: 'Actions',
      headerClassName: 'text-right',
      render: (b) => (
        <div className="flex items-center justify-end gap-1.5">
          <button title="Edit" onClick={() => openEdit(b)} className="grid h-8 w-8 place-items-center rounded-lg text-royal-500 transition-colors hover:bg-royal-500/10">
            <Pencil className="h-4 w-4" />
          </button>
          <button title="Unblock" onClick={() => handleUnblock(b.id)} className="grid h-8 w-8 place-items-center rounded-lg text-amber-500 transition-colors hover:bg-amber-500/10">
            <Unlock className="h-4 w-4" />
          </button>
        </div>
      ),
    },
  ]

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h2 className="font-display text-2xl font-bold">Blocked Slots</h2>
          <p className="text-sm text-slate-500 dark:text-slate-400">Slots you make unavailable appear here and on the booking page.</p>
        </div>
        <button onClick={openCreate} className="btn-neon py-2.5 px-5 text-sm">
          <Plus className="h-4 w-4" /> Block Slot
        </button>
      </div>

      <div className="glass rounded-3xl p-6">
        <Table columns={columns} rows={loading ? [] : blocks} empty={loading ? 'Loading...' : 'No blocked slots.'} />
      </div>

      <BlockSlotModal open={modalOpen} onClose={() => setModalOpen(false)} onSubmit={handleSubmit} editing={editing} />
    </div>
  )
}
