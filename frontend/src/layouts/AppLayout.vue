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
      <v-list nav>
        <!-- EMPLOYEE -->
        <template v-if="auth.isEmployee">
          <v-list-item
            prepend-icon="mdi-receipt-text"
            title="My Claims"
            to="/claims"
          />
          <v-list-item
            prepend-icon="mdi-plus-circle"
            title="Create Claim"
            to="/claim/new"
          />
          <v-list-item
            prepend-icon="mdi-account"
            title="Profile"
            to="/"
          />
        </template>

        <!-- MANAGER -->
        <template v-if="auth.isManager">
          <v-list-item
            prepend-icon="mdi-clipboard-check"
            title="Pending Claims"
            to="/pending-claims"
          />
          <v-list-item
            prepend-icon="mdi-account"
            title="Profile"
            to="/"
          />
        </template>

        <!-- FINANCE -->
        <template v-if="auth.isFinance">
          <v-list-item
            prepend-icon="mdi-cash-check"
            title="Approved Claims"
            to="/approved-claims"
          />
          <v-list-item
            prepend-icon="mdi-account"
            title="Profile"
            to="/"
          />
        </template>
      </v-list>

      <template v-slot:append>
        <div class="pa-2">
          <v-btn block prepend-icon="mdi-logout" style="background-color: #E53935; color: white;" @click="auth.logout">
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
  import { computed, ref, } from 'vue'
  import { useAuthStore } from '@/stores/auth'
  import { useTheme } from 'vuetify'

  const auth = useAuthStore()
  const theme = useTheme()

  const drawer = ref(false)

  const full_name = auth.fullname
</script>
