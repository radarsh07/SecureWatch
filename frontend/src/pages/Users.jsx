import { Plus } from 'lucide-react'
import { useState } from 'react'
import PasswordModal from '../components/PasswordModal.jsx'
import { useToast } from '../components/Toast.jsx'
import { Field, LoadError, Modal, Options, PageHeader, Skeleton } from '../components/ui.jsx'
import { api } from '../lib/api.js'
import { useAuth } from '../lib/auth.jsx'
import { label, timeAgo } from '../lib/format.js'
import { useApi } from '../lib/useApi.js'

export default function Users() {
  const { user: me } = useAuth()
  const { data: users, error, reload } = useApi('/users')
  const [editing, setEditing] = useState(null) // a user, or {} for a new one
  const [resetting, setResetting] = useState(null)

  return (
    <>
      <PageHeader title="Users" text="Admins manage users, rules and the audit trail. Security analysts review events and alerts.">
        <button className="button primary" onClick={() => setEditing({})}><Plus size={16} /> Add user</button>
      </PageHeader>
      <section className="panel flush">
        {!users ? (error ? <LoadError error={error} onRetry={reload} /> : <Skeleton rows={4} />) : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Name</th><th>Username</th><th>Role</th><th>Last sign-in</th><th>Account</th><th><span className="sr-only">Actions</span></th></tr></thead>
              <tbody>
                {users.map((u) => (
                  <tr key={u.id} className={u.enabled ? undefined : 'is-off'}>
                    <td><strong>{u.fullName}</strong>{u.id === me.id && <span className="quiet"> (you)</span>}</td>
                    <td className="mono">{u.username}</td>
                    <td className="nowrap">{label(u.role)}</td>
                    <td className="nowrap">{timeAgo(u.lastLoginAt)}</td>
                    <td>{u.enabled ? 'Active' : 'Disabled'}</td>
                    <td className="row-actions">
                      <button className="button small" onClick={() => setEditing(u)} aria-label={`Edit ${u.fullName}`}>Edit</button>
                      {u.id !== me.id && <button className="button small" onClick={() => setResetting(u)} aria-label={`Reset password for ${u.fullName}`}>Reset password</button>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
      {editing && <EditUser user={editing} isMe={editing.id === me.id} onClose={() => setEditing(null)} onSaved={reload} />}
      {resetting && <PasswordModal targetUser={resetting} onClose={() => setResetting(null)} />}
    </>
  )
}

function EditUser({ user, isMe, onClose, onSaved }) {
  const isNew = !user.id
  const toast = useToast()
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const fields = error?.fields || {}

  const submit = async (e) => {
    e.preventDefault()
    const form = new FormData(e.currentTarget)
    const fullName = form.get('fullName')
    const role = form.get('role') || user.role // a disabled select is not submitted
    setBusy(true)
    try {
      if (isNew) await api.post('/users', { username: form.get('username'), fullName, role, password: form.get('password') })
      else await api.patch(`/users/${user.id}`, { fullName, role, enabled: isMe || form.get('enabled') === 'on' })
      toast(isNew ? `${fullName} added` : `${fullName} updated`)
      onSaved()
      onClose()
    } catch (failure) {
      setError(failure)
      setBusy(false)
    }
  }

  return (
    <Modal title={isNew ? 'Add user' : `Edit ${user.fullName}`} onClose={onClose}>
      <form className="form" onSubmit={submit}>
        <Field label="Full name" error={fields.fullName}><input name="fullName" defaultValue={user.fullName} required maxLength={100} /></Field>
        {isNew && <Field label="Username" error={fields.username}><input name="username" autoCapitalize="none" autoComplete="off" required maxLength={50} /></Field>}
        <Field label="Role" hint={isMe ? 'You cannot change your own role.' : undefined}>
          <select name="role" defaultValue={user.role || 'ANALYST'} disabled={isMe}><Options values={['ANALYST', 'ADMIN']} /></select>
        </Field>
        {isNew && (
          <Field label="Password" error={fields.password} hint="At least 10 characters, with a letter and a number.">
            <input name="password" type="password" autoComplete="new-password" required />
          </Field>
        )}
        {!isNew && !isMe && <label className="check"><input type="checkbox" name="enabled" defaultChecked={user.enabled} /> Account is active</label>}
        {error && <p className="form-error" role="alert">{error.message}</p>}
        <div className="form-actions">
          <button type="button" className="button" onClick={onClose}>Cancel</button>
          <button className="button primary" disabled={busy}>{isNew ? 'Add user' : 'Save changes'}</button>
        </div>
      </form>
    </Modal>
  )
}
