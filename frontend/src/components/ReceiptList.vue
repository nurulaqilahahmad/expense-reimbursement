<template>
  <div>
    <div v-if="receipts.length > 0" class="d-flex flex-wrap ga-2 py-2">
      <v-chip
        v-for="receipt in receipts"
        :key="receipt.id"
        :prepend-icon="getIcon(receipt.contentType)"
        :closable="removable"
        :disabled="disabled"
        :close-label="`Remove ${receipt.filename}`"
        :title="`Open ${receipt.filename}`"
        size="small"
        @click="open(receipt)"
        @click:close="emit('remove', receipt)"
      >
        <span class="receipt-name text-truncate">{{ receipt.filename }}</span>
      </v-chip>
    </div>

    <span v-else-if="!removable" class="text-medium-emphasis">
      No receipt
    </span>

    <div v-if="error" class="text-caption text-error" role="alert">
      {{ error }}
    </div>
  </div>
</template>

<script setup>
  import { ref } from 'vue'

  import { openReceipt } from '@/services/receiptService'

  defineProps({
    receipts: { type: Array, required: true },
    removable: Boolean,
    disabled: Boolean,
  })

  const emit = defineEmits(['remove'])

  const error = ref('')

  async function open(receipt) {
    error.value = ''

    try {
      await openReceipt(receipt.id)
    }
    catch (err) {
      console.error(err)
      error.value = err.response?.data?.message || `Unable to open ${receipt.filename}. ${err.message}`
    }
  }

  function getIcon(contentType) {
    return contentType === 'application/pdf' ? 'mdi-file-pdf-box' : 'mdi-file-image'
  }
</script>

<style scoped>
  .receipt-name {
    max-width: 200px;
  }
</style>
