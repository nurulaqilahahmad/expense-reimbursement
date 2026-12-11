<template>
  <v-container class="py-8">
    <div class="mb-6">
      <h1 class="text-h4 font-weight-bold">Approved Claims</h1>
      <p class="text-medium-emphasis">Claims awaiting payment</p>
    </div>

    <v-progress-linear v-if="loading" indeterminate color="primary" class="mb-6" />

    <v-alert v-if="error" type="error" variant="tonal" class="mb-6" >
      {{ error }}
    </v-alert>

    <v-card v-if="!loading">
      <v-card-text>
        <v-table>
          <thead>
            <tr>
              <th>Employee</th>
              <th>Title</th>
              <th>Approved Date</th>
              <th>Total</th>
              <th>Status</th>
              <th></th>
            </tr>
          </thead>

          <tbody>
            <tr v-for="claim in claims" :key="claim.id">
              <td>{{ claim.employeeFullname || '-' }}</td>
              <td>{{ claim.title }}</td>
              <td>{{ formatDateTime(claim.approvedAt) }}</td>
              <td>RM {{ formatAmount(claim.totalAmount) }}</td>
              <td>
                <v-chip color="green" size="small" >
                  {{ claim.status }}
                </v-chip>
              </td>
              <td class="text-right">
                <v-btn color="primary" variant="text" @click="viewClaim(claim.id)" >
                  Review
                </v-btn>
              </td>
            </tr>

            <tr v-if="claims.length === 0">
              <td colspan="6" class="text-center py-8 text-medium-emphasis" >
                No approved claims awaiting payment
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
  import { getApprovedClaims, } from '@/services/claimService'

  const router = useRouter()

  const claims = ref([])
  const loading = ref(false)
  const error = ref('')

  async function loadClaims() {
    loading.value = true
    error.value = ''

    try {
      const response = await getApprovedClaims()
      claims.value = response.data
    }
    catch (err) {
      console.error(err)
      error.value = err.response?.data?.message || 'Unable to load approved claims.'
    }
    finally {
      loading.value = false
    }
  }

  function viewClaim(id) {
    router.push(`/finance/claim/${id}`)
  }

  function formatAmount(amount) {
    return Number(amount || 0).toFixed(2)
  }

  function formatDateTime(date) {
    if (!date) {
      return '-'
    }

    return new Date(date)
      .toLocaleString()
  }

  onMounted(() => {
    loadClaims()
  })
</script>
