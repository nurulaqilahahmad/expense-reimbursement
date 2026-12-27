import api from './api'

const claimApi = '/claims'

// EMPLOYEE endpoints

export function getMyClaims() {
  return api.get(`${claimApi}/claims-by-employee`)
}

export function getMyClaim(id) {
  return api.get(`${claimApi}/claim-by-employee/${id}`)
}

export function createClaim(data) {
  return api.post(claimApi, data)
}

export function updateClaim(id, data) {
  return api.put(`${claimApi}/${id}`, data)
}

export function submitClaim(id) {
  return api.post(`${claimApi}/${id}/submit`)
}

export function reviseClaim(id) {
  return api.post(`${claimApi}/${id}/revise`)
}

export function deleteClaim(id) {
  return api.delete(`${claimApi}/${id}`)
}

// MANAGER endpoints

export function getPendingClaims() {
  return api.get(`${claimApi}/pending`)
}

export function getPendingClaim(id) {
  return api.get(`${claimApi}/pending/${id}`)
}

export function approveClaim(id) {
  return api.post(`${claimApi}/${id}/approve`)
}

export function rejectClaim(id, reason) {
  return api.post(`${claimApi}/${id}/reject`,
    {
      reason,
    }
  )
}

// FINANCE endpoints

export function getApprovedClaims() {
  return api.get(`${claimApi}/approved`)
}

export function getApprovedClaim(id) {
  return api.get(`${claimApi}/approved/${id}`)
}

export function markClaimAsPaid(id) {
  return api.post(`${claimApi}/${id}/pay`)
}
