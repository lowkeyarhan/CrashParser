const STATUS_CLASS = {
  COMPLETED: 'ok',
  FAILED: 'bad',
  PROCESSING: 'busy',
  QUEUED: 'wait',
}

function formatTime(value) {
  return value ? new Date(value).toLocaleString() : '-'
}

export default function BatchList({ batches }) {
  return (
    <section className="card">
      <h2>Import batches</h2>
      {batches.length === 0 && <p className="muted">No imports yet.</p>}
      {batches.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>#</th>
                <th>File</th>
                <th>Status</th>
                <th>Total</th>
                <th>Added</th>
                <th>Duplicate</th>
                <th>Invalid</th>
                <th>Uploaded</th>
              </tr>
            </thead>
            <tbody>
              {batches.map((batch) => (
                <tr key={batch.id}>
                  <td>{batch.sequenceNumber}</td>
                  <td>{batch.filename}</td>
                  <td><span className={`badge ${STATUS_CLASS[batch.status] || ''}`}>{batch.status}</span></td>
                  <td>{batch.totalReports}</td>
                  <td>{batch.addedReports}</td>
                  <td>{batch.duplicateReports}</td>
                  <td>{batch.invalidReports}</td>
                  <td>{formatTime(batch.uploadedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          {batches.filter((b) => b.errorMessage).map((b) => (
            <p key={b.id} className="error">Import #{b.sequenceNumber}: {b.errorMessage}</p>
          ))}
        </div>
      )}
    </section>
  )
}
