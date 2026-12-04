<template>
  <v-container>
    <div class="d-flex justify-space-between align-center mb-6">
      <div>
        <h1 class="text-h4 font-weight-bold">My Claims</h1>
        <p class="text-medium-emphasis">View and manage your expense claims</p>
      </div>

      <v-btn
        color="primary"
        prepend-icon="mdi-plus"
        @click="goToCreateClaim"
      >
        New Claim
      </v-btn>
    </div>

    <v-progress-linear
      v-if="loading"
      indeterminate
      color="primary"
      class="mb-4"
    />

    <v-alert
      v-if="error"
      type="error"
      variant="tonal"
      class="mb-4"
    >
      {{ error }}
    </v-alert>

    <v-card v-if="!loading">
      <v-card-text>
        <v-table>
          <thead>
            <tr>
              <th>Title</th>
              <th>Status</th>
              <th>Total</th>
              <th>Submitted</th>
              <th></th>
            </tr>
          </thead>

          <tbody>
            <tr
              v-for="claim in claims"
              :key="claim.id"
            >
              <td>
                {{ claim.title }}
              </td>

              <td>
                <v-chip
                  :color="getStatusColor(claim.status)"
                  size="small"
                >
                  {{ claim.status }}
                </v-chip>
              </td>

              <td>
                RM {{ formatAmount(claim.totalAmount) }}
              </td>

              <td>
                {{ formatDate(claim.submissionDate) }}
              </td>

              <td class="text-right">
                <v-btn
                  variant="text"
                  size="small"
                  @click="viewClaim(claim.id)"
                >
                  View
                </v-btn>
              </td>
            </tr>

            <tr v-if="claims.length === 0">
              <td
                colspan="5"
                class="text-center py-8 text-medium-emphasis"
              >
                No claims found
              </td>
            </tr>
          </tbody>
        </v-table>
      </v-card-text>
    </v-card>
  </v-container>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { getMyClaims } from '@/services/claimService'

const router = useRouter()

const claims = ref([])
const loading = ref(false)
const error = ref('')

async function loadClaims() {
  loading.value = true
  error.value = ''

  try {
    const response = await getMyClaims()
    claims.value = response.data
  } catch (err) {
    console.error(err)

    error.value =
      'Unable to load your claims'
  } finally {
    loading.value = false
  }
}

function goToCreateClaim() {
  router.push('/claims/new')
}

function viewClaim(id) {
  router.push(`/claims/${id}`)
}

function formatAmount(amount) {
  if (amount == null) {
    return '0.00'
  }

  return Number(amount).toFixed(2)
}

function formatDate(date) {
  if (!date) {
    return '-'
  }

  return new Date(date).toLocaleDateString()
}

function getStatusColor(status) {
  switch (status) {
    case 'DRAFT':
      return 'grey'

    case 'SUBMITTED':
      return 'blue'

    case 'APPROVED':
      return 'green'

    case 'REJECTED':
      return 'red'

    case 'PAID':
      return 'teal'

    default:
      return 'grey'
  }
}

onMounted(() => {
  loadClaims()
})
</script>
