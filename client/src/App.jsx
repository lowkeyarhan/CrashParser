import { useCallback, useEffect, useState } from 'react'
import { getBatches, getIssues, resetAll } from './api.js'
import UploadForm from './components/UploadForm.jsx'
import BatchList from './components/BatchList.jsx'
import IssueList from './components/IssueList.jsx'
import IssueDetail from './components/IssueDetail.jsx'

export default function App() {
  const [batches, setBatches] = useState([])
  const [issues, setIssues] = useState([])
  const [statusFilter, setStatusFilter] = useState('')
  const [selectedId, setSelectedId] = useState(null)
  const [error, setError] = useState('')

  const refresh = useCallback(async () => {
    try {
      const [batchList, issueList] = await Promise.all([getBatches(), getIssues(statusFilter)])
      setBatches(batchList)
      setIssues(issueList)
      setError('')
    } catch (e) {
      setError(`Could not reach the backend: ${e.message}`)
    }
  }, [statusFilter])

  // Refresh when the page opens and whenever the status filter changes.
  useEffect(() => {
    refresh()
  }, [refresh])

  // Keep polling while any import is still queued or processing.
  const running = batches.some((b) => b.status === 'QUEUED' || b.status === 'PROCESSING')
  useEffect(() => {
    if (!running) return
    const timer = setInterval(refresh, 1500)
    return () => clearInterval(timer)
  }, [running, refresh])

  async function handleReset() {
    if (!confirm('Delete all imports, issues and uploaded files?')) return
    try {
      await resetAll()
      setSelectedId(null)
      await refresh()
    } catch (e) {
      setError(e.message)
    }
  }

  return (
    <div className="page">
      <header className="row space-between">
        <div>
          <h1>CrashParser</h1>
          <p className="muted">Upload weekly crash reports and see ranked issues.</p>
        </div>
        <button type="button" className="danger" onClick={handleReset}>Reset all data</button>
      </header>

      {error && <p className="error">{error}</p>}

      <UploadForm onUploaded={refresh} />
      <BatchList batches={batches} />
      <IssueList
        issues={issues}
        statusFilter={statusFilter}
        onStatusChange={setStatusFilter}
        selectedId={selectedId}
        onSelect={setSelectedId}
      />
      <IssueDetail issueId={selectedId} />
    </div>
  )
}
