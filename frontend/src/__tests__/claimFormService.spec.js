import { beforeEach, describe, expect, it, vi } from 'vitest'

import { saveClaimForm } from '@/services/claimFormService'
import { createClaim, updateClaim } from '@/services/claimService'
import { deleteReceipt, uploadReceipt } from '@/services/receiptService'

vi.mock('@/services/claimService', () => ({ createClaim: vi.fn(), updateClaim: vi.fn() }))
vi.mock('@/services/receiptService', () => ({ deleteReceipt: vi.fn(), uploadReceipt: vi.fn() }))

function formItem(overrides) {
  return {
    id: null,
    description: 'Taxi',
    amount: '10',
    expenseDate: '2026-12-01',
    category: 'TRANSPORT',
    receipts: [],
    newFiles: [],
    ...overrides,
  }
}

function newFile(name) {
  return { key: name, file: new File(['x'], name) }
}

describe('saveClaimForm', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    vi.spyOn(console, 'error').mockImplementation(() => {})
    uploadReceipt.mockImplementation(async (claimId, itemId, file) => ({
      data: { id: `receipt-${file.name}`, filename: file.name },
    }))
  })

  it('creates a claim and uploads each file to its own item', async () => {
    createClaim.mockResolvedValue({ data: { id: 'claim', items: [{ id: 'a' }, { id: 'b' }] } })
    const claim = {
      id: null,
      title: 'Trip',
      description: '',
      items: [formItem({ newFiles: [newFile('a.pdf')] }), formItem({ newFiles: [newFile('b.pdf')] })],
    }

    expect(await saveClaimForm(claim)).toEqual([])

    expect(uploadReceipt.mock.calls.map(([claimId, itemId, file]) => [claimId, itemId, file.name])).toEqual([
      ['claim', 'a', 'a.pdf'],
      ['claim', 'b', 'b.pdf'],
    ])
  })

  it('matches new items correctly when existing items are returned in another order', async () => {
    updateClaim.mockResolvedValue({ data: { id: 'claim', items: [{ id: 'y' }, { id: 'x' }, { id: 'new' }] } })
    const claim = {
      id: 'claim',
      title: 'Trip',
      description: '',
      items: [formItem({ id: 'x' }), formItem({ newFiles: [newFile('n.pdf')] }), formItem({ id: 'y' })],
    }

    await saveClaimForm(claim)

    expect(claim.items.map(item => item.id)).toEqual(['x', 'new', 'y'])
    expect(uploadReceipt.mock.calls[0][1]).toBe('new')
  })

  it('only retries the failed upload, without creating a second claim', async () => {
    createClaim.mockResolvedValue({ data: { id: 'claim', items: [{ id: 'a' }] } })
    updateClaim.mockResolvedValue({ data: { id: 'claim', items: [{ id: 'a' }] } })
    uploadReceipt.mockRejectedValueOnce({ response: { data: { message: 'File storage is currently unavailable' } } })
    const claim = {
      id: null,
      title: 'Trip',
      description: '',
      items: [formItem({ newFiles: [newFile('1.pdf'), newFile('2.pdf')] })],
    }

    expect(await saveClaimForm(claim)).toEqual(['1.pdf: File storage is currently unavailable'])
    expect(claim.items[0].receipts.map(receipt => receipt.filename)).toEqual(['2.pdf'])

    expect(await saveClaimForm(claim)).toEqual([])
    expect(createClaim).toHaveBeenCalledTimes(1)
    expect(uploadReceipt.mock.calls.map(call => call[2].name)).toEqual(['1.pdf', '2.pdf', '1.pdf'])
  })

  it('deletes only receipts marked as removed, and accepts ones already gone', async () => {
    updateClaim.mockResolvedValue({ data: { id: 'claim', items: [{ id: 'a' }] } })
    deleteReceipt.mockRejectedValueOnce({ response: { status: 404 } })
    const claim = {
      id: 'claim',
      title: 'Trip',
      description: '',
      items: [formItem({ id: 'a', receipts: [{ id: 'keep' }, { id: 'drop', removed: true }] })],
    }

    expect(await saveClaimForm(claim)).toEqual([])
    expect(deleteReceipt.mock.calls).toEqual([['drop']])
    expect(claim.items[0].receipts).toEqual([{ id: 'keep' }])
  })
})
