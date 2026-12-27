<template>
  <div>
    <div class="text-caption text-medium-emphasis mb-1">
      Receipts (JPG, PNG or PDF, up to 10 MB each)
    </div>

    <ReceiptList
      :receipts="keptReceipts"
      :disabled="disabled"
      removable
      @remove="removeReceipt"
    />

    <div v-if="newFiles.length > 0" class="d-flex flex-wrap ga-2 pb-2">
      <v-chip
        v-for="newFile in newFiles"
        :key="newFile.key"
        :disabled="disabled"
        :close-label="`Remove ${newFile.file.name}`"
        :title="newFile.file.name"
        prepend-icon="mdi-upload"
        size="small"
        closable
        @click:close="removeFile(newFile)"
      >
        <span class="file-name text-truncate">{{ newFile.file.name }}</span>
      </v-chip>
    </div>

    <v-btn
      variant="tonal"
      size="small"
      prepend-icon="mdi-paperclip"
      :disabled="disabled"
      @click="input.click()"
    >
      Add Receipts
    </v-btn>

    <input
      ref="input"
      type="file"
      class="d-none"
      aria-label="Add receipts"
      :accept="ACCEPTED_TYPES.join(',')"
      multiple
      @change="addFiles"
    >

    <div v-for="message in errors" :key="message" class="text-caption text-error mt-1" role="alert">
      {{ message }}
    </div>
  </div>
</template>

<script setup>
  import { computed, ref } from 'vue'

  import ReceiptList from './ReceiptList.vue'

  const ACCEPTED_TYPES = ['image/jpeg', 'image/png', 'application/pdf']
  const MAX_SIZE_BYTES = 10 * 1024 * 1024     // Same limit as spring.servlet.multipart.max-file-size

  defineProps({
    disabled: Boolean,
  })

  // Nothing is sent to the server here: files are uploaded and receipts deleted when the claim is saved
  const receipts = defineModel('receipts', { type: Array, required: true })
  const newFiles = defineModel('newFiles', { type: Array, required: true })

  const input = ref(null)
  const errors = ref([])

  const keptReceipts = computed(() => receipts.value.filter(receipt => !receipt.removed))

  function addFiles(event) {
    errors.value = []
    const accepted = []

    for (const file of event.target.files) {
      if (!ACCEPTED_TYPES.includes(file.type)) {
        errors.value.push(`${file.name} is not a JPG, PNG or PDF file.`)
      }
      else if (file.size > MAX_SIZE_BYTES) {
        errors.value.push(`${file.name} is larger than 10 MB.`)
      }
      else {
        accepted.push({ key: crypto.randomUUID(), file })
      }
    }

    newFiles.value = [...newFiles.value, ...accepted]
    event.target.value = ''     // Lets the same file be picked again after it is removed
  }

  function removeFile(newFile) {
    newFiles.value = newFiles.value.filter(other => other.key !== newFile.key)
  }

  function removeReceipt(receipt) {
    receipts.value = receipts.value.map(other =>
      other.id === receipt.id ? { ...other, removed: true } : other
    )
  }
</script>

<style scoped>
  .file-name {
    max-width: 200px;
  }
</style>
