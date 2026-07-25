import { useCallback, useEffect, useState } from 'react'
import { useLocation } from 'react-router-dom'
import { Plus, Pencil, Trash2, Eye, EyeOff } from 'lucide-react'
import { listEvents, createEvent, updateEvent, publishEvent, unpublishEvent, deleteEvent } from '../../services/adminService.js'
import { useToast } from '../../context/ToastContext.jsx'
import { useAdminUI } from '../../components/admin/AdminLayout.jsx'
import { mediaUrl } from '../../lib/api.js'
import Table from '../../components/ui/Table.jsx'
import Badge from '../../components/ui/Badge.jsx'
import TournamentModal from '../../components/admin/TournamentModal.jsx'

const STATUS_TONE = { PUBLISHED: 'green', DRAFT: 'amber', EXPIRED: 'slate' }

export default function Tournaments() {
  const toast = useToast()
  const { refreshToken } = useAdminUI()
  const location = useLocation()
  const [events, setEvents] = useState([])
  const [loading, setLoading] = useState(true)
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState(null)

  const load = useCallback(async () => {
    setLoading(true)
    try {
      setEvents(await listEvents())
    } catch (err) {
      toast.error(err?.message || 'Could not load events')
    } finally {
      setLoading(false)
    }
  }, [toast])

  useEffect(() => {
    load()
  }, [load, refreshToken])

  useEffect(() => {
    if (location.state?.openNew) {
      setEditing(null)
      setModalOpen(true)
    }
  }, [location.state])

  const handleSubmit = async (payload) => {
    if (editing) await updateEvent(editing.id, payload)
    else await createEvent(payload)
    toast.success(editing ? 'Event updated' : 'Event created')
    load()
  }

  const togglePublish = async (ev) => {
    try {
      if (ev.status === 'PUBLISHED') {
        await unpublishEvent(ev.id)
        toast.success('Event unpublished')
      } else {
        await publishEvent(ev.id)
        toast.success('Event published')
      }
      load()
    } catch (err) {
      toast.error(err?.message || 'Could not change status')
    }
  }

  const handleDelete = async (id) => {
    try {
      await deleteEvent(id)
      toast.success('Event deleted')
      load()
    } catch (err) {
      toast.error(err?.message || 'Could not delete')
    }
  }

  const columns = [
    {
      key: 'title',
      header: 'Event',
      render: (e) => (
        <div className="flex items-center gap-3">
          {e.posterMediaId ? (
            <img src={mediaUrl(e.posterMediaId)} alt="" className="h-12 w-9 rounded-lg object-cover" />
          ) : (
            <div className="grid h-12 w-9 place-items-center rounded-lg bg-slate-200 text-slate-400 dark:bg-white/10">-</div>
          )}
          <div>
            <p className="font-medium">{e.title}</p>
            <p className="text-xs text-slate-400">{e.eventDate}</p>
          </div>
        </div>
      ),
    },
    { key: 'window', header: 'Display Window', className: 'whitespace-nowrap text-xs', render: (e) => `${e.displayFrom} -> ${e.displayUntil}` },
    {
      key: 'locations',
      header: 'Locations',
      render: (e) => (
        <div className="flex flex-wrap gap-1">
          {(e.displayLocations || []).map((l) => (
            <Badge key={l} tone="royal">
              {l.replace('HOME_', '').replace('_', ' ')}
            </Badge>
          ))}
        </div>
      ),
    },
    { key: 'status', header: 'Status', render: (e) => <Badge tone={STATUS_TONE[e.status] || 'slate'}>{e.status}</Badge> },
    {
      key: 'actions',
      header: 'Actions',
      headerClassName: 'text-right',
      render: (e) => (
        <div className="flex items-center justify-end gap-1.5">
          <button
            title={e.status === 'PUBLISHED' ? 'Unpublish' : 'Publish'}
            onClick={() => togglePublish(e)}
            className="grid h-8 w-8 place-items-center rounded-lg text-green-500 transition-colors hover:bg-green-500/10"
          >
            {e.status === 'PUBLISHED' ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
          </button>
          <button title="Edit" onClick={() => { setEditing(e); setModalOpen(true) }} className="grid h-8 w-8 place-items-center rounded-lg text-royal-500 transition-colors hover:bg-royal-500/10">
            <Pencil className="h-4 w-4" />
          </button>
          <button title="Delete" onClick={() => handleDelete(e.id)} className="grid h-8 w-8 place-items-center rounded-lg text-red-500 transition-colors hover:bg-red-500/10">
            <Trash2 className="h-4 w-4" />
          </button>
        </div>
      ),
    },
  ]

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h2 className="font-display text-2xl font-bold">Tournaments / Events</h2>
          <p className="text-sm text-slate-500 dark:text-slate-400">Create events, upload posters/banners and publish them to the site.</p>
        </div>
        <button onClick={() => { setEditing(null); setModalOpen(true) }} className="btn-neon py-2.5 px-5 text-sm">
          <Plus className="h-4 w-4" /> Add Event
        </button>
      </div>

      <div className="glass rounded-3xl p-6">
        <Table columns={columns} rows={loading ? [] : events} empty={loading ? 'Loading...' : 'No events yet.'} />
      </div>

      <TournamentModal open={modalOpen} onClose={() => setModalOpen(false)} onSubmit={handleSubmit} editing={editing} />
    </div>
  )
}
