// All backend calls live here so components stay simple.

async function handle(response) {
  if (!response.ok) {
    let message = `Request failed (${response.status})`
    try {
      const body = await response.json()
      if (body.message) message = body.message
    } catch {
      // Keep the generic message if the body is not JSON.
    }
    throw new Error(message)
  }
  if (response.status === 204) return null
  return response.json()
}

export async function uploadFile(file) {
  const form = new FormData()
  form.append('file', file)
  return handle(await fetch('/api/imports', { method: 'POST', body: form }))
}

export async function getBatches() {
  return handle(await fetch('/api/imports'))
}

export async function getIssues(status) {
  const query = status ? `?status=${status}` : ''
  return handle(await fetch(`/api/issues${query}`))
}

export async function getIssueDetail(id) {
  return handle(await fetch(`/api/issues/${id}?page=0&size=50`))
}

export async function resetAll() {
  return handle(await fetch('/api/reset', { method: 'POST' }))
}
