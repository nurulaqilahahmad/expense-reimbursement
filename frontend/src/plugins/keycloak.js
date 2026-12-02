import Keycloak from 'keycloak-js'

const keycloak = new Keycloak({
  url: 'http://localhost:8081',
  realm: 'expense-reimbursement',
  clientId: 'expense-reimbursement-ui',
})

export default keycloak
