import { useEffect, useState } from 'react'
import { getIssueDetail } from '../api.js'

function formatTime(value) {
  return value ? new Date(value).toLocaleString() : '-'
}

export default function IssueDetail({ issueId }) {
  const [detail, setDetail] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    if (!issueId) return
    setError('')
    getIssueDetail(issueId).then(setDetail).catch((e) => setError(e.message))
  }, [issueId])

  if (!issueId) return null
  if (error) return <section className="card"><p className="error">{error}</p></section>
  if (!detail) return <section className="card"><p className="muted">Loading issue...</p></section>

  return (
    <section className="card">
      <h2>{detail.title}</h2>
      <div className="stats">
        <div><span className="muted">Status</span><strong>{detail.status}</strong></div>
        <div><span className="muted">Reports</span><strong>{detail.totalReports}</strong></div>
        <div><span className="muted">Affected users</span><strong>{detail.affectedUsers}</strong></div>
        <div><span className="muted">First seen</span><strong>{formatTime(detail.firstSeen)}</strong></div>
        <div><span className="muted">Last seen</span><strong>{formatTime(detail.lastSeen)}</strong></div>
      </div>

      <p className="muted">Releases: {detail.releases.length ? detail.releases.join(', ') : '-'}</p>

      <h3>Example stack trace</h3>
      <pre>{detail.exampleStackTrace || 'No trace'}</pre>

      <h3>Reports ({detail.reports.length} shown)</h3>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Report</th>
              <th>Time</th>
              <th>Release</th>
              <th>User</th>
              <th>Device</th>
              <th>Crashed</th>
            </tr>
          </thead>
          <tbody>
            {detail.reports.map((report) => (
              <tr key={report.id}>
                <td>{report.reportId}</td>
                <td>{formatTime(report.timestamp)}</td>
                <td>{report.release}</td>
                <td>{report.userId || '-'}</td>
                <td>{report.device}</td>
                <td>{report.crashed ? 'yes' : 'no'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  )
}
