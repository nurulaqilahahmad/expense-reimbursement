<template>
  <v-container class="py-8">
    <div class="d-flex align-center justify-space-between mb-6">
      <div class="d-flex align-center">
        <div>
          <v-btn icon="mdi-arrow-left" variant="text" class="mr-2" @click="goBack" />
          <h1 class="text-h4 font-weight-bold">Payment Review</h1>
          <p class="text-medium-emphasis mb-0">Review approved claim before payment</p>
        </div>
      </div>

      <v-chip v-if="claim" :color="claim.status === 'PAID' ? 'teal' : 'green'" size="large" >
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
        <v-card-title>Employee</v-card-title>

        <v-card-text>
          <div class="text-caption text-medium-emphasis">Employee</div>

          <div class="text-body-1 font-weight-medium">
            {{ claim.employeeFullname || '-' }}
          </div>
        </v-card-text>
      </v-card>

      <!-- CLAIM -->
      <v-card class="mb-6">
        <v-card-title>Claim Information</v-card-title>

        <v-card-text>
          <v-row>
            <v-col cols="12" md="6" >
              <div class="text-caption text-medium-emphasis">Title</div>
              <div class="text-body-1">{{ claim.title }}</div>
            </v-col>

            <v-col cols="12" md="6" >
              <div class="text-caption text-medium-emphasis">Total Amount</div>
              <div class="text-h6 font-weight-bold">RM {{ formatAmount(claim.totalAmount) }}</div>
            </v-col>

            <v-col cols="12">
              <div class="text-caption text-medium-emphasis">Description</div>
              <div>{{ claim.description || '-' }}</div>
            </v-col>

            <v-col cols="12" md="6">
              <div class="text-caption text-medium-emphasis">Submitted</div>
              <div>{{ formatDateTime(claim.submissionDate) }}</div>
            </v-col>

            <v-col cols="12" md="6">
              <div class="text-caption text-medium-emphasis">Approved</div>
              <div>{{ formatDateTime(claim.approvedAt) }}</div>
            </v-col>

            <v-col v-if="claim.paidAt" cols="12" md="6" >
              <div class="text-caption text-medium-emphasis">Paid</div>
              <div>{{ formatDateTime(claim.paidAt) }}</div>
            </v-col>
          </v-row>
        </v-card-text>
      </v-card>

      <!-- ITEMS -->
      <v-card class="mb-6">
        <v-card-title>Expense Items</v-card-title>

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

      <!-- ACTION -->
      <div v-if="claim.status === 'APPROVED'" class="d-flex justify-end" >
        <v-btn color="primary" prepend-icon="mdi-cash-check" @click="paymentDialog = true" >
          Mark as Paid
        </v-btn>
      </div>
    </template>

    <!-- PAYMENT CONFIRMATION -->
    <v-dialog v-model="paymentDialog" max-width="450" >
      <v-card>
        <v-card-title>Confirm Payment</v-card-title>

        <v-card-text>
          Mark this claim as paid?

          <div v-if="claim" class="text-h6 font-weight-bold mt-4" >
            RM {{ formatAmount(claim.totalAmount) }}
          </div>
        </v-card-text>

        <v-card-actions>
          <v-spacer />

          <v-btn variant="text" :disabled="paying" @click="paymentDialog = false" >
            Cancel
          </v-btn>

          <v-btn color="primary" :loading="paying" @click="payClaim" >
            Confirm Payment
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
  import { getApprovedClaim, markClaimAsPaid, } from '@/services/claimService'

  const route = useRoute()
  const router = useRouter()

  const claim = ref(null)

  const loading = ref(false)
  const paying = ref(false)

  const error = ref('')
  const paymentDialog = ref(false)

  async function loadClaim() {
    loading.value = true
    error.value = ''

    try {
      const response = await getApprovedClaim(route.params.id)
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

  async function payClaim() {
    paying.value = true
    error.value = ''

    try {
      const response = await markClaimAsPaid(claim.value.id)
      claim.value = response.data
      paymentDialog.value = false
    }
    catch (err) {
      console.error(err)
      paymentDialog.value = false
      error.value = getErrorMessage(err, 'Unable to mark claim as paid.')
    }
    finally {
      paying.value = false
    }
  }

  function goBack() {
    router.push('/approved-claims')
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

  function formatDateTime(date) {
    if (!date) {
      return '-'
    }

    return new Date(date).toLocaleString()
  }

  function formatCategory(category) {
    if (!category) {
      return '-'
    }

    return category.replaceAll('_', ' ')
  }

  function getErrorMessage(err, fallback) {
    return (err.response?.data?.message || fallback)
  }

  onMounted(() => {
    loadClaim()
  })
</script>
