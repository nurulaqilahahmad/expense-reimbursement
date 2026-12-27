import { defineStore } from 'pinia'
import keycloak from '@/plugins/keycloak'

export const useAuthStore = defineStore('auth', {
  getters: {
    fullname() {
      return (keycloak.tokenParsed?.given_name || '') + ' ' + (keycloak.tokenParsed?.family_name || '')
    },

    username() {
      return (keycloak.tokenParsed?.preferred_username || '')
    },

    roles() {
      return (keycloak.tokenParsed?.resource_access?.['expense-reimbursement-api']?.roles || [])
    },

    isEmployee() {
      return this.roles.includes('EMPLOYEE')
    },

    isManager() {
      return this.roles.includes('MANAGER')
    },

    isFinance() {
      return this.roles.includes('FINANCE')
    },

    isAdmin() {
      return this.roles.includes('ADMIN')
    },

    isPublic() {
      return this.isEmployee || this.isManager || this.isFinance || this.isAdmin
    }
  },

  actions: {
    logout() {
      keycloak.logout({
        redirectUri:
          window.location.origin,
      })
    },
  },
})
