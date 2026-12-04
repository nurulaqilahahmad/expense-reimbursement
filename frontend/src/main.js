import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'
import vuetify from './plugins/vuetify'
import keycloak from './plugins/keycloak'

keycloak
  .init({
    onLoad: 'login-required',
    pkceMethod: 'S256', // pkceMethod - Method for Proof Key Code Exchange, S256 - SHA256 based PKCE method
  })
  .then((authenticated) => {

    if (!authenticated) {
      keycloak.login()
      return
    }

//    console.log('Authenticated:', authenticated)
//    console.log('Token:', keycloak.token)
//    console.log('Token parsed:', keycloak.tokenParsed)
//    console.log('User ID:', keycloak.subject)

    const app = createApp(App)

    app.use(createPinia())
    app.use(router)
    app.use(vuetify)

    app.mount('#app')
  })
  .catch((error) => {
    console.error('Keycloak initialization failed', error)
  })
