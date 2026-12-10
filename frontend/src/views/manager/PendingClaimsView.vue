<template>
  <v-container class="py-8">
    <div class="mb-6">
      <h1 class="text-h4 font-weight-bold">Pending Claims</h1>
      <p class="text-medium-emphasis">Review expense claims submitted by employees</p>
    </div>

    <v-progress-linear v-if="loading" indeterminate color="primary" class="mb-6" />

    <v-alert v-if="error" type="error" variant="tonal" class="mb-6">
      {{ error }}
    </v-alert>

    <v-card v-if="!loading">
      <v-card-text>
        <v-table>
          <thead>
            <tr>
              <th>Employee</th>
              <th>Title</th>
              <th>Submitted</th>
              <th>Total</th>
              <th>Status</th>
              <th></th>
            </tr>
          </thead>

          <tbody>
            <tr v-for="claim in claims" :key="claim.id">
              <td>{{ claim.employeeUsername || '-' }}</td>
              <td>{{ claim.title }}</td>
              <td>{{ formatDate(claim.submissionDate) }}</td>
              <td>RM {{ formatAmount(claim.totalAmount) }}</td>
              <td>
                <v-chip color="blue" size="small" >
                  {{ claim.status }}
                </v-chip>
              </td>
              <td class="text-right">
                <v-btn color="primary" variant="text" @click="reviewClaim(claim.id)" >
                  Review
                </v-btn>
              </td>
            </tr>

            <tr v-if="claims.length === 0">
              <td colspan="6" class="text-center py-8 text-medium-emphasis">
                No pending claims
              </td>
            </tr>
          </tbody>
        </v-table>
      </v-card-text>
    </v-card>
  </v-container>
</template>

<script setup>
  import { onMounted, ref, } from 'vue'
  import { useRouter } from 'vue-router'
  import { getPendingClaims, } from '@/services/claimService'

  const router = useRouter()

  const claims = ref([])
  const loading = ref(false)
  const error = ref('')

  async function loadClaims() {
    loading.value = true
    error.value = ''

    try {
      const response = await getPendingClaims()
      claims.value = response.data
    }
    catch (err) {
      console.error(err)
      error.value = err.response?.data?.message || 'Unable to load pending claims.'
    }
    finally {
      loading.value = false
    }
  }

  function reviewClaim(id) {
    router.push(`/manager/claims/${id}`)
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
  
    return new Date(date)
      .toLocaleDateString()
  }

  onMounted(() => {
    loadClaims()
  })
</script>
