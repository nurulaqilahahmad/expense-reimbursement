import api from './api'

export function uploadReceipt(claimId, itemId, file) {
  return api.postForm(`/claims/${claimId}/items/${itemId}/receipts`, { file })
}

export function deleteReceipt(id) {
  return api.delete(`/receipts/${id}`)
}

export async function openReceipt(id) {
  // Opened before the request, because browsers block tabs that are not opened directly by a click
  const tab = window.open('', '_blank')

  if (!tab) {
    throw new Error('Your browser blocked the new tab.')
  }

  try {
    const response = await api.get(`/receipts/${id}/url`)
    tab.opener = null
    tab.location.replace(response.data.url)
  }
  catch (err) {
    tab.close()
    throw err
  }
}
