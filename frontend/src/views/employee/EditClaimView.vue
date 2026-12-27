<template>
  <v-container class="py-8">
    <div class="d-flex align-center mb-6">
      <div>
        <v-btn icon="mdi-arrow-left" variant="text" @click="goBack"/>

        <h1 class="text-h4 font-weight-bold pb-0 mb-0">
          Edit Claim
        </h1>

        <p class="text-medium-emphasis mb-0">
          Update your expense reimbursement claim
        </p>
      </div>
    </div>

    <v-alert v-if="error" type="error" variant="tonal" class="mb-6">
      {{ error }}
    </v-alert>

    <v-form ref="form" @submit.prevent="submitForm">
      <!-- CLAIM INFORMATION -->
      <v-card class="mb-6">
        <v-card-title>Claim Information</v-card-title>

        <v-card-text>
          <v-text-field
            v-model="claim.title"
            label="Claim title"
            placeholder="e.g. Client Meeting Expenses"
            :rules="titleRules"
            required
          />

          <v-textarea
            v-model="claim.description"
            label="Description"
            placeholder="Describe the purpose of this claim"
            rows="3"
          />
        </v-card-text>
      </v-card>

      <!-- EXPENSE ITEMS -->
      <v-card class="mb-6">
        <v-card-title class="d-flex justify-space-between align-center">
          <span>Expense Items</span>

          <v-btn
            color="primary"
            variant="tonal"
            prepend-icon="mdi-plus"
            @click="addItem"
          >
            Add Item
          </v-btn>
        </v-card-title>

        <v-card-text>
          <v-alert
            v-if="claim.items.length === 0"
            type="info"
            variant="tonal"
          >
            Add at least one expense item.
          </v-alert>

          <v-card
            v-for="(item, index) in claim.items"
            :key="item.key"
            variant="outlined"
            class="mb-4"
          >
            <v-card-title class="d-flex justify-space-between align-center">
              <span class="text-subtitle-1">
                Expense {{ index + 1 }}
              </span>

              <v-btn
                icon="mdi-delete-outline"
                color="error"
                variant="text"
                @click="removeItem(index)"
              />
            </v-card-title>

            <v-card-text>
              <v-row>
                <v-col cols="12" md="6">
                  <v-text-field
                    v-model="item.description"
                    label="Description"
                    placeholder="e.g. Grab to client office"
                    :rules="requiredRules"
                    required
                  />
                </v-col>

                <v-col cols="12" md="6">
                  <v-select
                    v-model="item.category"
                    label="Category"
                    :items="categories"
                    :rules="requiredRules"
                    required
                  />
                </v-col>

                <v-col cols="12" md="6">
                  <v-text-field
                    v-model="item.amount"
                    label="Amount"
                    prefix="RM"
                    type="number"
                    min="0.01"
                    step="0.01"
                    :rules="amountRules"
                    required
                  />
                </v-col>

                <v-col cols="12" md="6">
                  <v-text-field
                    v-model="item.expenseDate"
                    label="Expense Date"
                    type="date"
                    :rules="requiredRules"
                    required
                  />
                </v-col>

                <v-col cols="12">
                  <ReceiptField
                    v-model:receipts="item.receipts"
                    v-model:new-files="item.newFiles"
                    :disabled="saving"
                  />
                </v-col>
              </v-row>
            </v-card-text>
          </v-card>
        </v-card-text>
      </v-card>

      <!-- TOTAL -->
      <v-card class="mb-6">
        <v-card-text>
          <div class="d-flex justify-space-between align-center">
            <span class="text-h6">
              Total Amount
            </span>

            <span class="text-h5 font-weight-bold">
              RM {{ totalAmount }}
            </span>
          </div>
        </v-card-text>
      </v-card>

      <!-- ACTIONS -->
      <div class="d-flex justify-end ga-3">
        <v-btn variant="outlined" :disabled="saving" @click="goBack">
          Cancel
        </v-btn>

        <v-btn type="submit" color="primary" :loading="saving">
          Save Changes
        </v-btn>
      </div>
    </v-form>
  </v-container>
</template>

<script setup>
  import { onMounted, computed, reactive, ref, } from 'vue'
  import { useRoute, useRouter, } from 'vue-router'
  import ReceiptField from '@/components/ReceiptField.vue'
  import { saveClaimForm } from '@/services/claimFormService'
  import { getMyClaim } from '@/services/claimService'

  const route = useRoute()
  const router = useRouter()

  const form = ref(null)

  const claim = reactive({
    id: null,
    title: '',
    description: '',
    items: [],
  })

  const loading = ref(false)
  const saving = ref(false)
  const error = ref('')

  const categories = [
    'TRANSPORT',
    'MEAL',
    'ACCOMMODATION',
    'PARKING',
    'OFFICE_SUPPLIES',
    'OTHER',
  ]

  const titleRules = [
    value => !!value?.trim() || 'Title is required',
  ]

  const requiredRules = [
    value => !!value || 'This field is required',
  ]

  const amountRules = [
    value => !!value || 'Amount is required',
    value =>
      Number(value) > 0 ||
      'Amount must be greater than 0',
  ]

  const totalAmount = computed(() => {
    const total = claim.items.reduce(
      (sum, item) => {
        return sum + Number(item.amount || 0)
      },
      0
    )

    return total.toFixed(2)
  })

  async function loadClaim() {
    loading.value = true
    error.value = ''

    try {
      const response = await getMyClaim(route.params.id)
      const data = response.data

      if (data.status !== 'DRAFT') {
        error.value = 'Only draft claims can be edited.'
        return
      }

      claim.id = data.id
      claim.title = data.title
      claim.description = data.description || ''

      claim.items = data.items.map(item => ({
        key: item.id || crypto.randomUUID(),
        id: item.id,
        description: item.description,
        amount: item.amount,
        expenseDate: item.expenseDate,
        category: item.category,
        receipts: item.receipts,
        newFiles: [],
      }))
    }
    catch (err) {
      console.error(err)
      error.value = getErrorMessage(err, 'Unable to load claim.')
    }
    finally {
      loading.value = false
    }
  }

  function addItem() {
    claim.items.push({
      key: crypto.randomUUID(),
      id: null,
      description: '',
      amount: '',
      expenseDate: '',
      category: null,
      receipts: [],
      newFiles: [],
    })
  }

  function removeItem(index) {
    claim.items.splice(index, 1)
  }

  async function submitForm() {
    error.value = ''

    const validation = await form.value.validate()

    if (!validation.valid) {
      return
    }

    if (claim.items.length === 0) {
      error.value = 'Please add at least one expense item.'
      return
    }

    saving.value = true

    try {
      const failures = await saveClaimForm(claim)

      if (failures.length > 0) {
        error.value = `The claim was saved, but some receipts were not updated. ${failures.join('; ')}. Save again to retry, or remove those files.`
        window.scrollTo({ top: 0, behavior: 'smooth' })
        return
      }

      router.push(`/claims/${claim.id}`)
    }
    catch (err) {
      console.error(err)
      error.value = getErrorMessage(err)
    }
    finally {
      saving.value = false
    }
  }

  function goBack() {
    router.push(`/claims/${route.params.id}`)
  }

  function getErrorMessage(err) {
      if (err.response?.data?.message) {
        return err.response.data.message
      }

      return 'Unable to update claim.'
    }

  onMounted(() => {
    loadClaim()
  })
</script>
