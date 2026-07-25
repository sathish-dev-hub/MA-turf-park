import { useCallback, useEffect, useState } from 'react'
import { Trash2, Plus } from 'lucide-react'
import { listGalleryImages, addGalleryImage, deleteGalleryImage } from '../../services/adminService.js'
import { useToast } from '../../context/ToastContext.jsx'
import { useAdminUI } from '../../components/admin/AdminLayout.jsx'
import { mediaUrl } from '../../lib/api.js'
import Modal from '../../components/Modal.jsx'
import { Field, Input } from '../../components/ui/Field.jsx'
import ImageUpload from '../../components/admin/ImageUpload.jsx'

export default function GalleryAdmin() {
  const toast = useToast()
  const { refreshToken } = useAdminUI()
  const [images, setImages] = useState([])
  const [loading, setLoading] = useState(true)
  const [modalOpen, setModalOpen] = useState(false)
  const [mediaId, setMediaId] = useState(null)
  const [caption, setCaption] = useState('')
  const [saving, setSaving] = useState(false)

  const load = useCallback(async () => {
    setLoading(true)
    try {
      setImages(await listGalleryImages())
    } catch (err) {
      toast.error(err?.message || 'Could not load gallery')
    } finally {
      setLoading(false)
    }
  }, [toast])

  useEffect(() => {
    load()
  }, [load, refreshToken])

  const openAdd = () => {
    setMediaId(null)
    setCaption('')
    setModalOpen(true)
  }

  const submit = async (e) => {
    e.preventDefault()
    if (!mediaId) {
      toast.error('Please upload an image first.')
      return
    }
    setSaving(true)
    try {
      await addGalleryImage({ mediaId, caption: caption.trim() || null, sortOrder: images.length })
      toast.success('Image added to gallery')
      setModalOpen(false)
      load()
    } catch (err) {
      toast.error(err?.message || 'Could not add image')
    } finally {
      setSaving(false)
    }
  }

  const remove = async (id) => {
    try {
      await deleteGalleryImage(id)
      toast.success('Image removed')
      load()
    } catch (err) {
      toast.error(err?.message || 'Could not remove image')
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h2 className="font-display text-2xl font-bold">Gallery</h2>
          <p className="text-sm text-slate-500 dark:text-slate-400">Upload images shown on the public gallery. Published event images appear automatically.</p>
        </div>
        <button onClick={openAdd} className="btn-neon py-2.5 px-5 text-sm">
          <Plus className="h-4 w-4" /> Add Image
        </button>
      </div>

      <div className="glass rounded-3xl p-6">
        {loading ? (
          <p className="py-8 text-center text-sm text-slate-400">Loading...</p>
        ) : images.length === 0 ? (
          <p className="py-8 text-center text-sm text-slate-400">No gallery images yet.</p>
        ) : (
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">
            {images.map((img) => (
              <div key={img.id} className="group relative overflow-hidden rounded-2xl">
                <img src={mediaUrl(img.mediaId)} alt={img.caption || 'Gallery'} className="aspect-square w-full object-cover" />
                <button
                  onClick={() => remove(img.id)}
                  className="absolute right-2 top-2 grid h-8 w-8 place-items-center rounded-full bg-navy-950/70 text-white opacity-0 transition-opacity hover:bg-red-500 group-hover:opacity-100"
                  title="Remove"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
                {img.caption && (
                  <span className="absolute inset-x-0 bottom-0 truncate bg-gradient-to-t from-navy-950/80 to-transparent p-2 text-xs text-white">
                    {img.caption}
                  </span>
                )}
              </div>
            ))}
          </div>
        )}
      </div>

      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title="Add Gallery Image"
        footer={
          <>
            <button type="button" onClick={() => setModalOpen(false)} className="btn-outline py-2.5 px-6 text-sm">
              Cancel
            </button>
            <button type="submit" form="gallery-form" disabled={saving} className="btn-neon py-2.5 px-6 text-sm disabled:opacity-60">
              {saving ? 'Saving...' : 'Add Image'}
            </button>
          </>
        }
      >
        <form id="gallery-form" onSubmit={submit} className="space-y-4">
          <ImageUpload label="Image" mediaId={mediaId} onChange={setMediaId} aspect="aspect-video" />
          <Field label="Caption" hint="Optional.">
            <Input value={caption} maxLength={200} onChange={(e) => setCaption(e.target.value)} placeholder="e.g. Floodlit night match" />
          </Field>
        </form>
      </Modal>
    </div>
  )
}
