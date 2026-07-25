import { useRef, useState } from 'react'
import { Upload, X, Loader2 } from 'lucide-react'
import { uploadMedia, deleteMedia } from '../../services/adminService.js'
import { mediaUrl } from '../../lib/api.js'
import { useToast } from '../../context/ToastContext.jsx'

// Uploads a single image to the backend (stored as bytea) and reports the
// resulting media id via onChange. Shows a live preview.
export default function ImageUpload({ label, mediaId, onChange, aspect = 'aspect-video' }) {
  const inputRef = useRef(null)
  const toast = useToast()
  const [uploading, setUploading] = useState(false)
  // Ids uploaded in this session: safe to hard-delete on remove/replace since
  // they aren't yet referenced by a saved event/gallery entry.
  const sessionIds = useRef(new Set())
  const preview = mediaId ? mediaUrl(mediaId) : null

  const pick = () => inputRef.current?.click()

  // Best-effort cleanup of an orphan upload (one made in this session that the
  // admin then removed/replaced before saving). Ignores "in use" failures.
  const cleanupOrphan = async (id) => {
    if (id && sessionIds.current.has(id)) {
      sessionIds.current.delete(id)
      try {
        await deleteMedia(id)
      } catch {
        /* referenced elsewhere or already gone — leave it */
      }
    }
  }

  const remove = async () => {
    const removedId = mediaId
    onChange(null)
    await cleanupOrphan(removedId)
  }

  const onFile = async (e) => {
    const file = e.target.files?.[0]
    e.target.value = ''
    if (!file) return
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      toast.error('Only JPG, PNG or WEBP images are allowed.')
      return
    }
    setUploading(true)
    try {
      const previousId = mediaId
      const res = await uploadMedia(file)
      sessionIds.current.add(res.id)
      onChange(res.id)
      await cleanupOrphan(previousId)
    } catch (err) {
      toast.error(err?.message || 'Upload failed')
    } finally {
      setUploading(false)
    }
  }

  return (
    <div>
      {label && <label className="mb-1.5 block text-sm font-medium">{label}</label>}
      <div className={`relative w-full ${aspect} overflow-hidden rounded-2xl border border-dashed border-slate-300 bg-white/60 dark:border-white/15 dark:bg-white/5`}>
        {preview ? (
          <>
            <img src={preview} alt="preview" className="h-full w-full object-cover" />
            <button
              type="button"
              onClick={remove}
              className="absolute right-2 top-2 grid h-8 w-8 place-items-center rounded-full bg-navy-950/70 text-white hover:bg-navy-950"
              title="Remove"
            >
              <X className="h-4 w-4" />
            </button>
          </>
        ) : (
          <button type="button" onClick={pick} className="flex h-full w-full flex-col items-center justify-center gap-2 text-slate-400 hover:text-royal-500">
            {uploading ? <Loader2 className="h-6 w-6 animate-spin" /> : <Upload className="h-6 w-6" />}
            <span className="text-xs font-medium">{uploading ? 'Uploading...' : 'Click to upload (JPG/PNG/WEBP)'}</span>
          </button>
        )}
      </div>
      {preview && (
        <button type="button" onClick={pick} disabled={uploading} className="mt-2 text-xs font-medium text-royal-600 hover:underline dark:text-sky-accent">
          {uploading ? 'Uploading...' : 'Replace image'}
        </button>
      )}
      <input ref={inputRef} type="file" accept="image/jpeg,image/png,image/webp" className="hidden" onChange={onFile} />
    </div>
  )
}
