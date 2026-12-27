<template>
  <v-container class="py-8">
    <div class="d-flex align-center justify-space-between mb-6">
      <div class="d-flex align-center">
        <div>
          <v-btn icon="mdi-arrow-left" variant="text" class="mr-2" @click="goBack" />

          <h1 class="text-h4 font-weight-bold">
            Claim Details
          </h1>

          <p class="text-medium-emphasis mb-0">
            View your expense claim
          </p>
        </div>
      </div>

      <v-chip v-if="claim" :color="getStatusColor(claim.status)" size="large">
        {{ claim.status }}
      </v-chip>
    </div>

    <v-progress-linear v-if="loading" indeterminate color="primary" class="mb-6" />

    <v-alert v-if="error" type="error" variant="tonal" class="mb-6">
      {{ error }}
    </v-alert>

    <template v-if="claim && !loading">
      <!-- REJECTION -->
      <v-alert v-if="claim.status === 'REJECTED'" type="error" variant="tonal" class="mb-6" >
        <div class="font-weight-bold mb-1">
          Claim Rejected
        </div>

        <div>
          {{ claim.rejectionReason }}
        </div>
      </v-alert>

      <!-- CLAIM INFO -->
      <v-card class="mb-6">
        <v-card-title>Claim Information</v-card-title>

        <v-card-text>
          <v-row>
            <v-col cols="12" md="6">
              <div class="text-caption text-medium-emphasis">
                Title
              </div>

              <div class="text-body-1">
                {{ claim.title }}
              </div>
            </v-col>

            <v-col cols="12" md="6">
              <div class="text-caption text-medium-emphasis">
                Total Amount
              </div>

              <div class="text-body-1 font-weight-bold">
                RM {{ formatAmount(claim.totalAmount) }}
              </div>
            </v-col>

            <v-col cols="12">
              <div class="text-caption text-medium-emphasis">
                Description
              </div>

              <div class="text-body-1">
                {{ claim.description || '-' }}
              </div>
            </v-col>

            <v-col cols="12" md="6">
              <div class="text-caption text-medium-emphasis">
                Created at
              </div>

              <div class="text-body-1">
                {{ formatDateTime(claim.createdAt) }}
              </div>
            </v-col>

            <v-col cols="12" md="6">
              <div class="text-caption text-medium-emphasis">
                Submitted at
              </div>

              <div class="text-body-1">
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
              <tr v-for="item in claim.items" :key="item.id">
                <td>
                  {{ item.description }}
                </td>

                <td>
                  {{ formatCategory(item.category) }}
                </td>

                <td>
                  {{ formatDate(item.expenseDate) }}
                </td>

                <td><ReceiptList :receipts="item.receipts" /></td>

                <td class="text-right">
                  RM {{ formatAmount(item.amount) }}
                </td>
              </tr>
            </tbody>
          </v-table>
        </v-card-text>
      </v-card>

      <!-- ACTIONS -->
      <div class="d-flex justify-end ga-3">
        <template v-if="claim.status === 'DRAFT'">
          <v-btn color="error" variant="outlined" :loading="deleting" @click="deleteDialog = true">
            Delete
          </v-btn>

          <v-btn variant="outlined" @click="editClaim">
            Edit
          </v-btn>

          <v-btn color="primary" :loading="submitting" @click="submitCurrentClaim">
            Submit Claim
          </v-btn>
        </template>

        <template v-if="claim.status === 'REJECTED'">
          <v-btn color="primary" :loading="revising" @click="reviseCurrentClaim">
            Revise Claim
          </v-btn>
        </template>
      </div>
    </template>

    <!-- DELETE CONFIRMATION -->
    <v-dialog v-model="deleteDialog" max-width="450">
      <v-card>
        <v-card-title>Delete Claim</v-card-title>

        <v-card-text>
          Are you sure you want to delete this draft claim?
          This action cannot be undone.
        </v-card-text>

        <v-card-actions>
          <v-spacer />

          <v-btn variant="text" @click="deleteDialog = false">
            Cancel
          </v-btn>

          <v-btn color="error" :loading="deleting" @click="deleteCurrentClaim">
            Delete
          </v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-snackbar v-model="snackbar" color="success" prepend-icon="$success" location="center"
      text="Claim submitted successfully.">
      <template v-slot:actions>
        <v-btn variant="tonal"
          @click="snackbar = false" class="px-3"
          density="comfortable"
          rounded="lg"
          text="Close"/>
      </template>
    </v-snackbar>
  </v-container>
</template>

<script setup>
  import { onMounted, ref, } from 'vue'
  import { useRoute, useRouter, } from 'vue-router'
  import ReceiptList from '@/components/ReceiptList.vue'
  import { getMyClaim, reviseClaim, submitClaim, deleteClaim, } from '@/services/claimService'

  const route = useRoute()
  const router = useRouter()

  const claim = ref(null)

  const loading = ref(false)
  const error = ref('')
  const snackbar = ref(false)

  const submitting = ref(false)
  const deleting = ref(false)
  const revising = ref(false)

  const deleteDialog = ref(false)

  async function loadClaim() {
    loading.value = true
    error.value = ''

    try {
      const response = await getMyClaim(route.params.id)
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

  async function submitCurrentClaim() {
    submitting.value = true
    error.value = ''
    snackbar.value = true

    try {
      const response = await submitClaim(claim.value.id)
      claim.value = response.data
    }
    catch (err) {
      console.error(err)
      error.value = getErrorMessage(err, 'Unable to submit claim.')
    }
    finally {
      submitting.value = false
    }
  }

  async function reviseCurrentClaim() {
    revising.value = true
    error.value = ''

    try {
      const response = await reviseClaim(claim.value.id)
      claim.value = response.data
    }
    catch (err) {
      console.error(err)
      error.value = getErrorMessage(err, 'Unable to revise claim.')
    }
    finally {
      revising.value = false
    }
  }

  async function deleteCurrentClaim() {
    deleting.value = true
    error.value = ''

    try {
      await deleteClaim(claim.value.id)
      router.push('/claims')
    }
    catch (err) {
      console.error(err)
      deleteDialog.value = false
      error.value = getErrorMessage(err, 'Unable to delete claim.')
    }
    finally {
      deleting.value = false
    }
  }

  function editClaim() {
    router.push(`/claims/${claim.value.id}/edit`)
  }

  function goBack() {
    router.push('/claims')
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

  function getErrorMessage(err, defaultMessage) {
    return (err.response?.data?.message || defaultMessage)
  }

  onMounted(() => {
    loadClaim()
  })
</script>
