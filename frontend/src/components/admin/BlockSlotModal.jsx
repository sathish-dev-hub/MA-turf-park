import { useEffect, useMemo, useState } from 'react'
import Modal from '../Modal.jsx'
import { Field, Input, Select, Textarea } from '../ui/Field.jsx'
import { TIME_SLOTS, addHours } from '../../data/turfs'

const REASONS = ['Maintenance', 'Private Event', 'Tournament', 'Rain', 'Electrical Work', 'Owner Booking', 'Other']
const MAX_HOURS = 4
const todayISO = () => new Date().toLocaleDateString('en-CA')

// Slot index of a start-time label; -1 if not found.
const indexOf = (label) => TIME_SLOTS.indexOf(label)

export default function BlockSlotModal({ open, onClose, onSubmit, editing }) {
  const [date, setDate] = useState(todayISO())
  const [startTime, setStartTime] = useState(TIME_SLOTS[0])
  const [endTime, setEndTime] = useState(addHours(TIME_SLOTS[0], 1))
  const [reason, setReason] = useState(REASONS[0])
  const [customReason, setCustomReason] = useState('')
  const [notes, setNotes] = useState('')
  const [error, setError] = useState(null)
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    if (!open) return
    if (editing) {
      setDate(editing.date)
      setStartTime(TIME_SLOTS[editing.startSlotIndex] || TIME_SLOTS[0])
      setEndTime(addHours(TIME_SLOTS[editing.startSlotIndex] || TIME_SLOTS[0], editing.hours || 1))
      setReason(REASONS.includes(editing.reason) ? editing.reason : 'Other')
      setCustomReason(REASONS.includes(editing.reason) ? editing.customReason || '' : editing.reason || '')
      setNotes(editing.notes || '')
    } else {
      setDate(todayISO())
      setStartTime(TIME_SLOTS[0])
      setEndTime(addHours(TIME_SLOTS[0], 1))
      setReason(REASONS[0])
      setCustomReason('')
      setNotes('')
    }
    setError(null)
  }, [open, editing])

  // Valid end times are start+1 .. start+MAX_HOURS, bounded by the 10 PM close.
  const endOptions = useMemo(() => {
    const startIdx = indexOf(startTime)
    if (startIdx === -1) return []
    const opts = []
    for (let h = 1; h <= MAX_HOURS && startIdx + h <= TIME_SLOTS.length; h += 1) {
      opts.push(addHours(startTime, h))
    }
    return opts
  }, [startTime])

  // Keep end time valid whenever the start changes.
  useEffect(() => {
    if (endOptions.length && !endOptions.includes(endTime)) setEndTime(endOptions[0])
  }, [endOptions, endTime])

  const submit = async (e) => {
    e.preventDefault()
    const startIdx = indexOf(startTime)
    const endIdx = indexOf(endTime) === -1 ? startIdx + endOptions.indexOf(endTime) + 1 : indexOf(endTime)
    const hours = endIdx - startIdx
    if (hours < 1 || hours > MAX_HOURS) {
      setError('Duration must be between 1 and 4 hours.')
      return
    }
    if (reason === 'Other' && !customReason.trim()) {
      setError('Please enter a custom reason.')
      return
    }
    setSaving(true)
    setError(null)
    try {
      await onSubmit({
        date,
        startSlotIndex: startIdx,
        hours,
        reason,
        customReason: reason === 'Other' ? customReason.trim() : null,
        notes: notes.trim() || null,
      })
      onClose()
    } catch (err) {
      setError(err?.message || 'Could not block the slot.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={editing ? 'Edit Blocked Slot' : 'Block Slot'}
      subtitle="Make a turf slot unavailable for booking."
      footer={
        <>
          <button type="button" onClick={onClose} className="btn-outline py-2.5 px-6 text-sm">
            Cancel
          </button>
          <button type="submit" form="block-slot-form" disabled={saving} className="btn-neon py-2.5 px-6 text-sm disabled:opacity-60">
            {saving ? 'Saving...' : editing ? 'Save Changes' : 'Block Slot'}
          </button>
        </>
      }
    >
      <form id="block-slot-form" onSubmit={submit} className="space-y-4">
        <p className="rounded-xl bg-royal-50 px-3 py-2 text-xs text-royal-700 dark:bg-royal-600/15 dark:text-sky-accent">
          This blocks the slot across the whole arena.
        </p>

        <Field label="Date" required>
          <Input type="date" value={date} min={todayISO()} onChange={(e) => setDate(e.target.value)} />
        </Field>

        <div className="grid grid-cols-2 gap-4">
          <Field label="Start Time" required>
            <Select value={startTime} onChange={(e) => setStartTime(e.target.value)}>
              {TIME_SLOTS.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </Select>
          </Field>
          <Field label="End Time" required>
            <Select value={endTime} onChange={(e) => setEndTime(e.target.value)}>
              {endOptions.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </Select>
          </Field>
        </div>

        <Field label="Reason" required>
          <Select value={reason} onChange={(e) => setReason(e.target.value)}>
            {REASONS.map((r) => (
              <option key={r} value={r}>
                {r}
              </option>
            ))}
          </Select>
        </Field>

        {reason === 'Other' && (
          <Field label="Custom Reason" required>
            <Input value={customReason} maxLength={200} onChange={(e) => setCustomReason(e.target.value)} placeholder="Describe the reason" />
          </Field>
        )}

        <Field label="Notes" hint="Optional internal note.">
          <Textarea rows={2} value={notes} maxLength={2000} onChange={(e) => setNotes(e.target.value)} />
        </Field>

        {error && <p className="text-sm text-red-500">{error}</p>}
      </form>
    </Modal>
  )
}
