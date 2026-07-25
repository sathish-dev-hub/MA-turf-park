import { useEffect, useMemo, useState } from 'react'
import Modal from '../Modal.jsx'
import { Field, Input, Select, Textarea } from '../ui/Field.jsx'
import ImageUpload from './ImageUpload.jsx'
import { turfs, TIME_SLOTS, addHours } from '../../data/turfs'

const LOCATIONS = [
  { key: 'HOME_HERO', label: 'Home Hero Banner' },
  { key: 'HOME_ANNOUNCEMENT', label: 'Home Announcement' },
  { key: 'BOOKING_PAGE', label: 'Booking Page' },
  { key: 'GALLERY', label: 'Gallery' },
]
const MAX_HOURS = 4
const todayISO = () => new Date().toLocaleDateString('en-CA')
const NONE = ''

export default function TournamentModal({ open, onClose, onSubmit, editing }) {
  const [form, setForm] = useState(blank())
  const [locations, setLocations] = useState([])
  const [error, setError] = useState(null)
  const [saving, setSaving] = useState(false)

  function blank() {
    return {
      title: '',
      description: '',
      posterMediaId: null,
      bannerMediaId: null,
      eventDate: todayISO(),
      displayFrom: todayISO(),
      displayUntil: todayISO(),
      registrationLink: '',
      blockTurfSlug: NONE,
      blockStartTime: TIME_SLOTS[0],
      blockEndTime: addHours(TIME_SLOTS[0], 1),
    }
  }

  useEffect(() => {
    if (!open) return
    if (editing) {
      const start = editing.blockStartSlot != null ? TIME_SLOTS[editing.blockStartSlot] : TIME_SLOTS[0]
      const endIdx = editing.blockEndSlot != null ? editing.blockEndSlot : editing.blockStartSlot != null ? editing.blockStartSlot + 1 : 1
      setForm({
        title: editing.title || '',
        description: editing.description || '',
        posterMediaId: editing.posterMediaId || null,
        bannerMediaId: editing.bannerMediaId || null,
        eventDate: editing.eventDate || todayISO(),
        displayFrom: editing.displayFrom || todayISO(),
        displayUntil: editing.displayUntil || todayISO(),
        registrationLink: editing.registrationLink || '',
        blockTurfSlug: editing.blockTurfSlug || NONE,
        blockStartTime: start,
        blockEndTime: TIME_SLOTS[endIdx] || addHours(start, 1),
      })
      setLocations(editing.displayLocations || [])
    } else {
      setForm(blank())
      setLocations([])
    }
    setError(null)
  }, [open, editing])

  const set = (k, v) => setForm((f) => ({ ...f, [k]: v }))

  const endOptions = useMemo(() => {
    const startIdx = TIME_SLOTS.indexOf(form.blockStartTime)
    if (startIdx === -1) return []
    const opts = []
    for (let h = 1; h <= MAX_HOURS && startIdx + h <= TIME_SLOTS.length; h += 1) opts.push(addHours(form.blockStartTime, h))
    return opts
  }, [form.blockStartTime])

  useEffect(() => {
    if (endOptions.length && !endOptions.includes(form.blockEndTime)) set('blockEndTime', endOptions[0])
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [endOptions])

  const toggleLocation = (key) =>
    setLocations((prev) => (prev.includes(key) ? prev.filter((l) => l !== key) : [...prev, key]))

  const submit = async (e) => {
    e.preventDefault()
    if (!form.title.trim()) return setError('Title is required.')
    if (form.displayFrom > form.displayUntil) return setError('Display "from" must be on or before "until".')

    let blockTurfSlug = null
    let blockStartSlot = null
    let blockEndSlot = null
    if (form.blockTurfSlug) {
      const s = TIME_SLOTS.indexOf(form.blockStartTime)
      const eIdx = TIME_SLOTS.indexOf(form.blockEndTime)
      const endSlot = eIdx === -1 ? s + endOptions.indexOf(form.blockEndTime) + 1 : eIdx
      if (endSlot <= s) return setError('Block end time must be after start time.')
      blockTurfSlug = form.blockTurfSlug
      blockStartSlot = s
      blockEndSlot = endSlot
    }

    setSaving(true)
    setError(null)
    try {
      await onSubmit({
        title: form.title.trim(),
        description: form.description.trim() || null,
        posterMediaId: form.posterMediaId,
        bannerMediaId: form.bannerMediaId,
        eventDate: form.eventDate,
        displayFrom: form.displayFrom,
        displayUntil: form.displayUntil,
        registrationLink: form.registrationLink.trim() || null,
        displayLocations: locations,
        blockTurfSlug,
        blockStartSlot,
        blockEndSlot,
      })
      onClose()
    } catch (err) {
      setError(err?.message || 'Could not save the event.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <Modal
      open={open}
      onClose={onClose}
      maxWidth="max-w-2xl"
      title={editing ? 'Edit Event' : 'Add Tournament / Event'}
      subtitle="Publish it to show banners, announcements and booking notices."
      footer={
        <>
          <button type="button" onClick={onClose} className="btn-outline py-2.5 px-6 text-sm">
            Cancel
          </button>
          <button type="submit" form="tournament-form" disabled={saving} className="btn-neon py-2.5 px-6 text-sm disabled:opacity-60">
            {saving ? 'Saving...' : editing ? 'Save Changes' : 'Create Event'}
          </button>
        </>
      }
    >
      <form id="tournament-form" onSubmit={submit} className="space-y-4">
        <Field label="Tournament Title" required>
          <Input value={form.title} maxLength={160} onChange={(e) => set('title', e.target.value)} placeholder="e.g. Football 5s Championship" />
        </Field>

        <Field label="Description">
          <Textarea rows={3} value={form.description} onChange={(e) => set('description', e.target.value)} placeholder="What the event is about" />
        </Field>

        <div className="grid gap-4 sm:grid-cols-2">
          <ImageUpload label="Poster Image" mediaId={form.posterMediaId} onChange={(id) => set('posterMediaId', id)} aspect="aspect-[3/4]" />
          <ImageUpload label="Banner Image" mediaId={form.bannerMediaId} onChange={(id) => set('bannerMediaId', id)} aspect="aspect-video" />
        </div>

        <div className="grid gap-4 sm:grid-cols-3">
          <Field label="Event Date" required>
            <Input type="date" value={form.eventDate} onChange={(e) => set('eventDate', e.target.value)} />
          </Field>
          <Field label="Display From" required>
            <Input type="date" value={form.displayFrom} onChange={(e) => set('displayFrom', e.target.value)} />
          </Field>
          <Field label="Display Until" required>
            <Input type="date" value={form.displayUntil} onChange={(e) => set('displayUntil', e.target.value)} />
          </Field>
        </div>

        <Field label="Registration Link" hint="Optional external form / WhatsApp link.">
          <Input value={form.registrationLink} onChange={(e) => set('registrationLink', e.target.value)} placeholder="https://..." />
        </Field>

        <Field label="Display Locations" hint="Choose where this event appears on the public site.">
          <div className="grid grid-cols-2 gap-2">
            {LOCATIONS.map((loc) => (
              <label
                key={loc.key}
                className={`flex cursor-pointer items-center gap-2 rounded-xl border px-3 py-2.5 text-sm transition-colors ${
                  locations.includes(loc.key)
                    ? 'border-royal-500 bg-royal-500/10 text-royal-700 dark:text-sky-accent'
                    : 'border-slate-200 dark:border-white/10'
                }`}
              >
                <input type="checkbox" checked={locations.includes(loc.key)} onChange={() => toggleLocation(loc.key)} className="accent-royal-600" />
                {loc.label}
              </label>
            ))}
          </div>
        </Field>

        <div className="rounded-2xl border border-slate-200 p-4 dark:border-white/10">
          <p className="mb-3 text-sm font-medium">Block slots for this event (optional)</p>
          <div className="grid gap-4 sm:grid-cols-3">
            <Field label="Turf">
              <Select value={form.blockTurfSlug} onChange={(e) => set('blockTurfSlug', e.target.value)}>
                <option value={NONE}>Don't block</option>
                {turfs.map((t) => (
                  <option key={t.id} value={t.id}>
                    {t.name}
                  </option>
                ))}
              </Select>
            </Field>
            <Field label="Start Time">
              <Select value={form.blockStartTime} disabled={!form.blockTurfSlug} onChange={(e) => set('blockStartTime', e.target.value)}>
                {TIME_SLOTS.map((t) => (
                  <option key={t} value={t}>
                    {t}
                  </option>
                ))}
              </Select>
            </Field>
            <Field label="End Time">
              <Select value={form.blockEndTime} disabled={!form.blockTurfSlug} onChange={(e) => set('blockEndTime', e.target.value)}>
                {endOptions.map((t) => (
                  <option key={t} value={t}>
                    {t}
                  </option>
                ))}
              </Select>
            </Field>
          </div>
          <p className="mt-2 text-xs text-slate-400">On publish, these slots on the event date become unavailable for booking.</p>
        </div>

        {error && <p className="text-sm text-red-500">{error}</p>}
      </form>
    </Modal>
  )
}
