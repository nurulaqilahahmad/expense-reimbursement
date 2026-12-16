import axios from 'axios'
import keycloak from '@/plugins/keycloak'

const api = axios.create({
  baseURL: 'http://localhost:8080/api',
})

api.interceptors.request.use(
  async (config) => {
    try {
      await keycloak.updateToken(30)
      config.headers.Authorization = `Bearer ${keycloak.token}`
      return config
    }
    catch (error) {
      console.error('Failed to refresh access token', error)
      keycloak.login()
      return Promise.reject(error)
    }
  }
)

export default api
