<template>
  <v-app>
    <v-main>
      <v-container>
        <v-card class="pa-6">
          <v-icon icon="mdi-invert-colors"
            @click="theme.toggle()" />

          <v-card-title>
            Expense Reimbursement System
          </v-card-title>

          <v-card-text>
            Vue + Vite + Vuetify is working.
          </v-card-text>

          <v-btn color="primary">
            <v-icon icon="mdi-home-account" />
            Test Button
          </v-btn>
        </v-card>
      </v-container>
    </v-main>
  </v-app>
</template>

<script setup>
  import { useTheme } from 'vuetify'

  const theme = useTheme()
</script>
