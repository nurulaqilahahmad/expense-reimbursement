import { createClaim, updateClaim } from './claimService'
import { deleteReceipt, uploadReceipt } from './receiptService'

/**
 * Saves the claim form, then applies its receipt changes.
 *
 * The form is updated as each step succeeds, so saving it again after a failure only retries what is left.
 * Returns a message for each receipt that failed; throws if the claim itself could not be saved.
 */
export async function saveClaimForm(claim) {
  const payload = {
    title: claim.title.trim(),
    description: claim.description?.trim() || null,

    items: claim.items.map(item => ({
      id: item.id,
      description: item.description.trim(),
      amount: Number(item.amount),
      expenseDate: item.expenseDate,
      category: item.category,
    })),
  }

  const response = claim.id
    ? await updateClaim(claim.id, payload)
    : await createClaim(payload)

  claim.id = response.data.id
  assignNewItemIds(claim.items, response.data.items)

  const failures = []

  for (const item of claim.items) {
    await deleteRemovedReceipts(item, failures)
    await uploadNewFiles(claim.id, item, failures)
  }

  return failures
}

// The API returns new items in the order they were sent
function assignNewItemIds(items, savedItems) {
  const knownIds = new Set(items.map(item => item.id))
  const newIds = savedItems.map(item => item.id).filter(id => !knownIds.has(id))

  items.filter(item => !item.id).forEach((item, index) => {
    item.id = newIds[index]
  })
}

async function deleteRemovedReceipts(item, failures) {
  for (const receipt of item.receipts.filter(receipt => receipt.removed)) {
    try {
      await deleteReceipt(receipt.id)
    }
    catch (err) {
      // Not found means it is already gone
      if (err.response?.status !== 404) {
        failures.push(describeFailure(receipt.filename, err, 'could not be removed'))
        continue
      }
    }

    item.receipts = item.receipts.filter(other => other.id !== receipt.id)
  }
}

async function uploadNewFiles(claimId, item, failures) {
  for (const newFile of item.newFiles) {
    try {
      const response = await uploadReceipt(claimId, item.id, newFile.file)
      item.receipts.push(response.data)
      item.newFiles = item.newFiles.filter(other => other.key !== newFile.key)
    }
    catch (err) {
      failures.push(describeFailure(newFile.file.name, err, 'could not be uploaded'))
    }
  }
}

function describeFailure(filename, err, fallback) {
  console.error(err)
  return `${filename}: ${err.response?.data?.message || fallback}`
}
