import { useEffect, useRef, useState } from 'react'
import { Upload, Loader2, Phone, ShieldCheck } from 'lucide-react'
import Modal from './Modal.jsx'
import { Field, Input } from './ui/Field.jsx'
import { mediaUrl, ApiError } from '../lib/api.js'
import { useToast } from '../context/ToastContext.jsx'
import { updateProfile, uploadProfileImage, changeMobileSendOtp, changeMobileVerifyOtp } from '../services/profileService.js'

const ALLOWED = ['image/jpeg', 'image/png', 'image/webp']
const MAX_BYTES = 5 * 1024 * 1024

export default function EditProfileModal({ open, onClose, token, profile, onSaved }) {
  const toast = useToast()
  const fileRef = useRef(null)
  const [name, setName] = useState('')
  const [imageId, setImageId] = useState(null)
  const [preview, setPreview] = useState(null)
  const [uploading, setUploading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [dragging, setDragging] = useState(false)

  // Mobile-change sub-flow
  const [newMobile, setNewMobile] = useState('')
  const [otpSent, setOtpSent] = useState(false)
  const [otp, setOtp] = useState('')
  const [sendingOtp, setSendingOtp] = useState(false)
  const [verifying, setVerifying] = useState(false)

  useEffect(() => {
    if (!open || !profile) return
    setName(profile.fullName || '')
    setImageId(profile.profileImageId || null)
    setPreview(profile.profileImageId ? mediaUrl(profile.profileImageId) : null)
    setNewMobile('')
    setOtp('')
    setOtpSent(false)
  }, [open, profile])

  const initial = (name || profile?.fullName || 'U').charAt(0).toUpperCase()

  const handleFile = async (file) => {
    if (!file) return
    if (!ALLOWED.includes(file.type)) {
      toast.error('Only JPG, PNG or WEBP images are allowed.')
      return
    }
    if (file.size > MAX_BYTES) {
      toast.error('Image must be 5 MB or smaller.')
      return
    }
    setUploading(true)
    try {
      const res = await uploadProfileImage(token, file)
      setImageId(res.id)
      setPreview(mediaUrl(res.id))
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Upload failed')
    } finally {
      setUploading(false)
    }
  }

  const onDrop = (e) => {
    e.preventDefault()
    setDragging(false)
    handleFile(e.dataTransfer.files?.[0])
  }

  const save = async (e) => {
    e.preventDefault()
    if (name.trim().length < 3 || name.trim().length > 50) {
      toast.error('Name must be 3-50 characters.')
      return
    }
    setSaving(true)
    try {
      const updated = await updateProfile(token, { fullName: name.trim(), profileImageId: imageId })
      toast.success('Profile updated')
      onSaved(updated)
      onClose()
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not save profile')
    } finally {
      setSaving(false)
    }
  }

  const sendOtp = async () => {
    if (!/^\d{10}$/.test(newMobile)) {
      toast.error('Enter a valid 10-digit mobile number.')
      return
    }
    setSendingOtp(true)
    try {
      await changeMobileSendOtp(token, newMobile)
      setOtpSent(true)
      toast.success('OTP sent to your new WhatsApp number.')
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not send OTP')
    } finally {
      setSendingOtp(false)
    }
  }

  const verifyOtp = async () => {
    if (!otp.trim()) {
      toast.error('Enter the OTP.')
      return
    }
    setVerifying(true)
    try {
      const updated = await changeMobileVerifyOtp(token, newMobile, otp.trim())
      toast.success('Mobile number updated')
      onSaved(updated)
      setOtpSent(false)
      setNewMobile('')
      setOtp('')
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not verify OTP')
    } finally {
      setVerifying(false)
    }
  }

  return (
    <Modal
      open={open}
      onClose={onClose}
      maxWidth="max-w-lg"
      title="Edit Profile"
      footer={
        <>
          <button type="button" onClick={onClose} className="btn-outline py-2.5 px-6 text-sm">
            Cancel
          </button>
          <button type="submit" form="edit-profile-form" disabled={saving || uploading} className="btn-neon py-2.5 px-6 text-sm disabled:opacity-60">
            {saving ? 'Saving...' : 'Save Changes'}
          </button>
        </>
      }
    >
      <form id="edit-profile-form" onSubmit={save} className="space-y-5">
        {/* Photo */}
        <div className="flex items-center gap-4">
          {preview ? (
            <img src={preview} alt="Profile" className="h-20 w-20 rounded-full object-cover ring-2 ring-royal-500/40" />
          ) : (
            <span className="grid h-20 w-20 place-items-center rounded-full bg-gradient-to-br from-royal-600 to-sky-accent font-display text-3xl font-extrabold text-white shadow-neon">
              {initial}
            </span>
          )}
          <div
            onClick={() => fileRef.current?.click()}
            onDragOver={(e) => {
              e.preventDefault()
              setDragging(true)
            }}
            onDragLeave={() => setDragging(false)}
            onDrop={onDrop}
            className={`flex flex-1 cursor-pointer flex-col items-center justify-center rounded-2xl border border-dashed p-4 text-center text-xs transition-colors ${
              dragging ? 'border-royal-500 bg-royal-500/10' : 'border-slate-300 dark:border-white/15'
            }`}
          >
            {uploading ? <Loader2 className="h-5 w-5 animate-spin text-royal-500" /> : <Upload className="h-5 w-5 text-slate-400" />}
            <span className="mt-1 font-medium text-slate-500 dark:text-slate-400">
              {uploading ? 'Uploading...' : 'Drag & drop or click to upload'}
            </span>
            <span className="text-[10px] text-slate-400">JPG, PNG, WEBP · max 5 MB</span>
          </div>
          <input ref={fileRef} type="file" accept="image/jpeg,image/png,image/webp" className="hidden" onChange={(e) => { handleFile(e.target.files?.[0]); e.target.value = '' }} />
        </div>

        {/* Name */}
        <Field label="Full Name" required>
          <Input value={name} maxLength={50} onChange={(e) => setName(e.target.value)} placeholder="Your name" />
        </Field>
      </form>

      {/* Mobile change (separate, OTP-verified) */}
      <div className="mt-6 rounded-2xl border border-slate-200 p-4 dark:border-white/10">
        <div className="mb-3 flex items-center gap-2">
          <Phone className="h-4 w-4 text-royal-600 dark:text-sky-accent" />
          <p className="text-sm font-medium">Change Mobile Number</p>
        </div>
        <p className="mb-3 text-xs text-slate-400">
          Current: <span className="font-semibold text-slate-600 dark:text-slate-300">{profile?.mobileNumber}</span>
        </p>

        {!otpSent ? (
          <div className="flex gap-2">
            <Input
              value={newMobile}
              inputMode="numeric"
              placeholder="New 10-digit mobile"
              onChange={(e) => setNewMobile(e.target.value.replace(/\D/g, '').slice(0, 10))}
            />
            <button type="button" onClick={sendOtp} disabled={sendingOtp} className="btn-neon shrink-0 py-2 px-4 text-sm disabled:opacity-60">
              {sendingOtp ? '...' : 'Send OTP'}
            </button>
          </div>
        ) : (
          <div className="space-y-3">
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Enter the OTP sent to <span className="font-semibold">{newMobile}</span>.
            </p>
            <div className="flex gap-2">
              <Input value={otp} inputMode="numeric" placeholder="6-digit OTP" onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))} />
              <button type="button" onClick={verifyOtp} disabled={verifying} className="btn-neon shrink-0 py-2 px-4 text-sm disabled:opacity-60">
                <ShieldCheck className="h-4 w-4" /> {verifying ? '...' : 'Verify'}
              </button>
            </div>
            <button type="button" onClick={() => { setOtpSent(false); setOtp('') }} className="text-xs text-slate-400 underline-offset-4 hover:underline">
              Use a different number
            </button>
          </div>
        )}
      </div>
    </Modal>
  )
}
