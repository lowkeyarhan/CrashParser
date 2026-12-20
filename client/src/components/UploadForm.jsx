import { useState } from 'react'
import { uploadFile } from '../api.js'

export default function UploadForm({ onUploaded }) {
  const [file, setFile] = useState(null)
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState('')

  async function submit(event) {
    event.preventDefault()
    if (!file) return
    setBusy(true)
    setMessage('')
    try {
      const batch = await uploadFile(file)
      setMessage(`Queued ${batch.filename} as import #${batch.sequenceNumber}`)
      setFile(null)
      event.target.reset()
      onUploaded()
    } catch (error) {
      setMessage(`Upload failed: ${error.message}`)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form className="card upload" onSubmit={submit}>
      <div>
        <h2>Upload reports</h2>
        <p className="muted">Choose a weekly .txt file. Import weeks in order.</p>
      </div>
      <div className="row">
        <input
          type="file"
          accept=".txt"
          onChange={(e) => setFile(e.target.files[0] || null)}
          disabled={busy}
        />
        <button type="submit" disabled={!file || busy}>
          {busy ? 'Uploading...' : 'Upload'}
        </button>
      </div>
      {message && <p className="muted">{message}</p>}
    </form>
  )
}
