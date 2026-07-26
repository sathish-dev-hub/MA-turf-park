import { useEffect, useState } from 'react'
import Modal from '../Modal.jsx'
import { Field, Textarea } from '../ui/Field.jsx'

// Confirms an admin rejection and captures an optional reason that is stored on
// the booking's status history and surfaced to both the admin table and the customer.
export default function RejectBookingModal({ open, onClose, onSubmit, booking }) {
  const [reason, setReason] = useState('')
  const [error, setError] = useState(null)
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    if (!open) return
    setReason('')
    setError(null)
  }, [open])

  const submit = async (e) => {
    e.preventDefault()
    setSaving(true)
    setError(null)
    try {
      await onSubmit(reason.trim() || null)
      onClose()
    } catch (err) {
      setError(err?.message || 'Could not reject the booking.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <Modal
      open={open}
      onClose={onClose}
      title="Reject Booking"
      subtitle={booking ? `${booking.code || booking.id} · ${booking.name}` : undefined}
      footer={
        <>
          <button type="button" onClick={onClose} className="btn-outline py-2.5 px-6 text-sm">
            Cancel
          </button>
          <button type="submit" form="reject-booking-form" disabled={saving} className="btn-neon py-2.5 px-6 text-sm disabled:opacity-60">
            {saving ? 'Rejecting...' : 'Reject Booking'}
          </button>
        </>
      }
    >
      <form id="reject-booking-form" onSubmit={submit} className="space-y-4">
        <Field label="Reason / comment" hint="Optional — shared with the customer to explain the rejection.">
          <Textarea
            rows={3}
            value={reason}
            maxLength={200}
            onChange={(e) => setReason(e.target.value)}
            placeholder="e.g. Slot is no longer available"
          />
        </Field>
        {error && <p className="text-sm text-red-500">{error}</p>}
      </form>
    </Modal>
  )
}
