<template>
  <v-app>
    <v-app-bar class="px-12">
      <v-app-bar-title>
        ExBurse
        <v-icon icon="mdi-invert-colors" @click="theme.toggle()"/>
      </v-app-bar-title>
      <div @click.stop="drawer = !drawer" style="cursor: pointer;">
        <p class="text-h6"><v-icon icon="mdi-account" /> {{ full_name }}</p>
      </div>
    </v-app-bar>

    <v-navigation-drawer
      v-model="drawer"
      location="right"
      temporary
    >
      <v-list>
        <!-- EMPLOYEE -->
        <v-list-item v-if="employee" prepend-icon="mdi-view-dashboard" title="My Claims" @click="goToMyClaims"></v-list-item>
        <!-- MANAGER -->
        <v-list-item v-if="manager" prepend-icon="mdi-view-dashboard" title="Pending Claims" @click="goToPendingClaims"></v-list-item>
        <!-- FINANCE -->
        <v-list-item v-if="finance" prepend-icon="mdi-view-dashboard" title="Approved Claims" @click="goToApprovedClaims"></v-list-item>
      </v-list>

      <template v-slot:append>
        <div class="pa-2">
          <v-btn block style="background-color: #E53935; color: white;" @click="logout">
            Logout
          </v-btn>
        </div>
      </template>
    </v-navigation-drawer>

    <v-main>
      <router-view />
    </v-main>
  </v-app>
</template>

<script setup>
  import { useTheme } from 'vuetify'
  import keycloak from '@/plugins/keycloak'
  import { ref, watch } from 'vue'
  import { useRouter } from 'vue-router'

  const theme = useTheme()
  const full_name = keycloak.tokenParsed?.given_name + " " + keycloak.tokenParsed?.family_name

  console.log(full_name)
  const router = useRouter()

  const drawer = ref(false)
  const group = ref(null)

  const employee = keycloak.hasResourceRole('EMPLOYEE', 'expense-reimbursement-api')
  const manager = keycloak.hasResourceRole('MANAGER', 'expense-reimbursement-api')
  const finance = keycloak.hasResourceRole('FINANCE', 'expense-reimbursement-api')

  watch(group, () => {
    drawer.value = false
  })

  function goToMyClaims() {
    router.push('/claims')
  }

  function goToPendingClaims() {
    router.push('/pending-claims')
  }

  function goToApprovedClaims() {
    router.push('/approved-claims')
  }

  function logout() {
    const redirectUri = new URL(import.meta.env.BASE_URL, window.location.origin).href
    console.log(redirectUri)
    return keycloak.logout({ redirectUri })
  }
</script>
