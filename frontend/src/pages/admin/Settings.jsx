import { useCallback, useEffect, useState } from 'react'
import { Save } from 'lucide-react'
import { getSettings, updateSettings } from '../../services/adminService.js'
import { useToast } from '../../context/ToastContext.jsx'
import { useAdminUI } from '../../components/admin/AdminLayout.jsx'
import { Field, Input, Textarea } from '../../components/ui/Field.jsx'

const EMPTY = {
  arenaName: '',
  whatsappNumber: '',
  contactPhonePrimary: '',
  contactPhoneSecondary: '',
  contactEmail: '',
  addressLine: '',
  maxBookingHours: 4,
  bookingWindowDays: 7,
}

export default function Settings() {
  const toast = useToast()
  const { refreshToken } = useAdminUI()
  const [form, setForm] = useState(EMPTY)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)

  const load = useCallback(async () => {
    setLoading(true)
    try {
      const s = await getSettings()
      setForm({
        arenaName: s.arenaName || '',
        whatsappNumber: s.whatsappNumber || '',
        contactPhonePrimary: s.contactPhonePrimary || '',
        contactPhoneSecondary: s.contactPhoneSecondary || '',
        contactEmail: s.contactEmail || '',
        addressLine: s.addressLine || '',
        maxBookingHours: s.maxBookingHours ?? 4,
        bookingWindowDays: s.bookingWindowDays ?? 7,
      })
    } catch (err) {
      toast.error(err?.message || 'Could not load settings')
    } finally {
      setLoading(false)
    }
  }, [toast])

  useEffect(() => {
    load()
  }, [load, refreshToken])

  const set = (k, v) => setForm((f) => ({ ...f, [k]: v }))

  const submit = async (e) => {
    e.preventDefault()
    setSaving(true)
    try {
      await updateSettings({
        ...form,
        maxBookingHours: Number(form.maxBookingHours),
        bookingWindowDays: Number(form.bookingWindowDays),
        contactPhonePrimary: form.contactPhonePrimary || null,
        contactPhoneSecondary: form.contactPhoneSecondary || null,
        contactEmail: form.contactEmail || null,
        addressLine: form.addressLine || null,
      })
      toast.success('Settings saved')
    } catch (err) {
      toast.error(err?.message || 'Could not save settings')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <h2 className="font-display text-2xl font-bold">Settings</h2>
        <p className="text-sm text-slate-500 dark:text-slate-400">Arena details, contact info and booking rules.</p>
      </div>

      <form onSubmit={submit} className="glass rounded-3xl p-6 space-y-4">
        {loading ? (
          <p className="py-6 text-center text-sm text-slate-400">Loading...</p>
        ) : (
          <>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Arena Name" required>
                <Input value={form.arenaName} onChange={(e) => set('arenaName', e.target.value)} />
              </Field>
              <Field label="WhatsApp Number" required hint="Country code + number, e.g. 918524940394.">
                <Input value={form.whatsappNumber} onChange={(e) => set('whatsappNumber', e.target.value)} />
              </Field>
              <Field label="Contact Phone (Primary)">
                <Input value={form.contactPhonePrimary} onChange={(e) => set('contactPhonePrimary', e.target.value)} />
              </Field>
              <Field label="Contact Phone (Secondary)">
                <Input value={form.contactPhoneSecondary} onChange={(e) => set('contactPhoneSecondary', e.target.value)} />
              </Field>
              <Field label="Contact Email">
                <Input type="email" value={form.contactEmail} onChange={(e) => set('contactEmail', e.target.value)} />
              </Field>
              <Field label="Address">
                <Textarea rows={2} value={form.addressLine} onChange={(e) => set('addressLine', e.target.value)} />
              </Field>
              <Field label="Max Booking Hours" hint="1-8">
                <Input type="number" min={1} max={8} value={form.maxBookingHours} onChange={(e) => set('maxBookingHours', e.target.value)} />
              </Field>
              <Field label="Booking Window (days ahead)" hint="1-60">
                <Input type="number" min={1} max={60} value={form.bookingWindowDays} onChange={(e) => set('bookingWindowDays', e.target.value)} />
              </Field>
            </div>
            <div>
              <button type="submit" disabled={saving} className="btn-neon py-2.5 px-6 text-sm disabled:opacity-60">
                <Save className="h-4 w-4" /> {saving ? 'Saving...' : 'Save Settings'}
              </button>
            </div>
          </>
        )}
      </form>
    </div>
  )
}
