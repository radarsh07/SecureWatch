import { useState } from 'react'
import { api } from '../lib/api.js'
import { useAuth } from '../lib/auth.jsx'
import { useToast } from './Toast.jsx'
import { Field, Modal } from './ui.jsx'

/** Changes your own password, or resets another user's when targetUser is given. */
export default function PasswordModal({ targetUser, onClose }) {
  const { setUser } = useAuth()
  const toast = useToast()
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const submit = async (e) => {
    e.preventDefault()
    const form = Object.fromEntries(new FormData(e.currentTarget))
    setBusy(true)
    try {
      if (targetUser) await api.put(`/users/${targetUser.id}/password`, { password: form.newPassword })
      else setUser(await api.put('/auth/password', form))
      toast(targetUser ? `Password reset for ${targetUser.fullName}` : 'Password changed')
      onClose()
    } catch (failure) {
      setError(failure)
      setBusy(false)
    }
  }

  const passwordError = error?.fields.newPassword || error?.fields.password
  return (
    <Modal title={targetUser ? `Reset password for ${targetUser.fullName}` : 'Change your password'} onClose={onClose}>
      <form className="form" onSubmit={submit}>
        {!targetUser && (
          <Field label="Current password">
            <input name="currentPassword" type="password" autoComplete="current-password" required />
          </Field>
        )}
        <Field label="New password" error={passwordError} hint="At least 10 characters, with a letter and a number.">
          <input name="newPassword" type="password" autoComplete="new-password" required />
        </Field>
        {error && !passwordError && <p className="form-error" role="alert">{error.message}</p>}
        <div className="form-actions">
          <button type="button" className="button" onClick={onClose}>Cancel</button>
          <button className="button primary" disabled={busy}>{targetUser ? 'Reset password' : 'Change password'}</button>
        </div>
      </form>
    </Modal>
  )
}
