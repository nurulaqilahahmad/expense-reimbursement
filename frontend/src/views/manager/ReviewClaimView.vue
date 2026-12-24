<template>
  <v-container class="py-8">
    <div class="d-flex align-center justify-space-between mb-6">
      <div class="d-flex align-center">
        <div>
          <v-btn icon="mdi-arrow-left" variant="text" class="mr-2" @click="goBack" />

          <h1 class="text-h4 font-weight-bold">
            Review Claim
          </h1>

          <p class="text-medium-emphasis mb-0">
            Review employee expense claim
          </p>
        </div>
      </div>

      <v-chip v-if="claim" color="blue" size="large" >
        {{ claim.status }}
      </v-chip>
    </div>

    <v-progress-linear v-if="loading" indeterminate color="primary" class="mb-6" />

    <v-alert v-if="error" type="error" variant="tonal" class="mb-6" >
      {{ error }}
    </v-alert>

    <template v-if="claim && !loading">
      <!-- EMPLOYEE -->
      <v-card class="mb-6">
        <v-card-title>
          Employee
        </v-card-title>

        <v-card-text>
          <div class="text-caption text-medium-emphasis">
            Submitted By
          </div>

          <div class="text-body-1 font-weight-medium">
            {{ claim.employeeFullname || '-' }}
          </div>
        </v-card-text>
      </v-card>

      <!-- CLAIM INFO -->
      <v-card class="mb-6">
        <v-card-title>
          Claim Information
        </v-card-title>

        <v-card-text>
          <v-row>
            <v-col cols="12" md="6" >
              <div class="text-caption text-medium-emphasis">
                Title
              </div>

              <div>
                {{ claim.title }}
              </div>
            </v-col>

            <v-col cols="12" md="6" >
              <div class="text-caption text-medium-emphasis">
                Total Amount
              </div>

              <div class="font-weight-bold">
                RM {{ formatAmount(claim.totalAmount) }}
              </div>
            </v-col>

            <v-col cols="12">
              <div class="text-caption text-medium-emphasis">
                Description
              </div>

              <div>
                {{ claim.description || '-' }}
              </div>
            </v-col>

            <v-col cols="12" md="6" >
              <div class="text-caption text-medium-emphasis">
                Submitted Date
              </div>

              <div>
                {{ formatDate(claim.submissionDate) }}
              </div>
            </v-col>
          </v-row>
        </v-card-text>
      </v-card>

      <!-- ITEMS -->
      <v-card class="mb-6">
        <v-card-title>
          Expense Items
        </v-card-title>

        <v-card-text>
          <v-table>
            <thead>
              <tr>
                <th>Description</th>
                <th>Category</th>
                <th>Date</th>
                <th>Receipts</th>
                <th class="text-right">Amount</th>
              </tr>
            </thead>

            <tbody>
              <tr v-for="item in claim.items" :key="item.id" >
                <td>{{ item.description }}</td>
                <td>{{ formatCategory(item.category) }}</td>
                <td>{{ formatDate(item.expenseDate) }}</td>
                <td><ReceiptList :receipts="item.receipts" /></td>
                <td class="text-right">RM {{ formatAmount(item.amount) }}</td>
              </tr>
            </tbody>
          </v-table>
        </v-card-text>
      </v-card>

      <!-- ACTIONS -->
      <div v-if="claim.status === 'SUBMITTED'" class="d-flex justify-end ga-3" >
        <v-btn color="error" variant="outlined" @click="rejectDialog = true" >
          Reject
        </v-btn>

        <v-btn color="success" :loading="approving" @click="approveCurrentClaim" >
          Approve
        </v-btn>
      </div>
    </template>

    <!-- REJECTION DIALOG -->
    <v-dialog v-model="rejectDialog" max-width="500" >
      <v-card>
        <v-card-title>
          Reject Claim
        </v-card-title>

        <v-card-text>
          <p class="mb-4">
            Please provide a reason for rejecting this claim.
          </p>

          <v-textarea v-model="rejectionReason" label="Rejection reason" rows="4" :error-messages="rejectionError" />
        </v-card-text>

        <v-card-actions>
          <v-spacer />

          <v-btn variant="text" :disabled="rejecting" @click="closeRejectDialog" >
            Cancel
          </v-btn>

          <v-btn color="error" :loading="rejecting" @click="rejectCurrentClaim" >
            Reject Claim
          </v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>
  </v-container>
</template>

<script setup>
  import { onMounted, ref, } from 'vue'
  import { useRoute, useRouter, } from 'vue-router'
  import ReceiptList from '@/components/ReceiptList.vue'
  import { getPendingClaim, approveClaim, rejectClaim, } from '@/services/claimService'

  const route = useRoute()
  const router = useRouter()

  const claim = ref(null)

  const loading = ref(false)
  const approving = ref(false)
  const rejecting = ref(false)

  const error = ref('')

  const rejectDialog = ref(false)
  const rejectionReason = ref('')
  const rejectionError = ref('')

  async function loadClaim() {
    loading.value = true
    error.value = ''

    try {
      const response = await getPendingClaim(route.params.id)
      claim.value = response.data
    }
    catch (err) {
      console.error(err)
      error.value = getErrorMessage(err, 'Unable to load claim.')
    }
    finally {
      loading.value = false
    }
  }

  async function approveCurrentClaim() {
    approving.value = true
    error.value = ''

    try {
      await approveClaim(claim.value.id)
      router.push('/pending-claims')
    }
    catch (err) {
      console.error(err)

      error.value = getErrorMessage(err, 'Unable to approve claim.')
    }
    finally {
      approving.value = false
    }
  }

  async function rejectCurrentClaim() {
    rejectionError.value = ''

    if (!rejectionReason.value.trim()) {
      rejectionError.value = 'Rejection reason is required.'
      return
    }

    rejecting.value = true
    error.value = ''

    try {
      await rejectClaim(claim.value.id, rejectionReason.value.trim())
      router.push('/pending-claims')
    }
    catch (err) {
      console.error(err)
      error.value = getErrorMessage(err, 'Unable to reject claim.')
    }
    finally {
      rejecting.value = false
    }
  }

  function closeRejectDialog() {
    rejectDialog.value = false
    rejectionReason.value = ''
    rejectionError.value = ''
  }

  function goBack() {
    router.push('/pending-claims')
  }

  function formatAmount(amount) {
    return Number(amount || 0).toFixed(2)
  }

  function formatDate(date) {
    if (!date) {
      return '-'
    }

    return new Date(date).toLocaleDateString()
  }

  function formatCategory(category) {
    if (!category) {
      return '-'
    }

    return category.replaceAll('_', ' ')
  }

  function getErrorMessage(err, fallback) {
    return (
      err.response?.data?.message ||
      fallback
    )
  }

  onMounted(() => {
    loadClaim()
  })
</script>
