const STATUSES = ['', 'NEW', 'ONGOING', 'BACK', 'QUIET']
const BADGE = { NEW: 'new', ONGOING: 'ok', BACK: 'back', QUIET: 'quiet' }

function formatTime(value) {
  return value ? new Date(value).toLocaleString() : '-'
}

export default function IssueList({ issues, statusFilter, onStatusChange, selectedId, onSelect }) {
  return (
    <section className="card">
      <div className="row space-between">
        <h2>Ranked issues</h2>
        <div className="tabs">
          {STATUSES.map((status) => (
            <button
              key={status || 'ALL'}
              type="button"
              className={statusFilter === status ? 'tab active' : 'tab'}
              onClick={() => onStatusChange(status)}
            >
              {status || 'ALL'}
            </button>
          ))}
        </div>
      </div>

      {issues.length === 0 && <p className="muted">No issues to show.</p>}

      <div className="issue-list">
        {issues.map((issue, index) => (
          <button
            type="button"
            key={issue.id}
            className={issue.id === selectedId ? 'issue selected' : 'issue'}
            onClick={() => onSelect(issue.id)}
          >
            <span className="rank">{index + 1}</span>
            <span className="issue-main">
              <span className="issue-title">{issue.title}</span>
              <span className="muted small">
                {issue.totalReports} reports · {issue.affectedUsers} users total · {issue.currentBatchUsers} users now · last seen {formatTime(issue.lastSeen)}
              </span>
            </span>
            <span className={`badge ${BADGE[issue.status] || ''}`}>{issue.status}</span>
          </button>
        ))}
      </div>
    </section>
  )
}
