package com.nurulaqilahahmad.expense_reimbursement.event;

import java.util.List;

/** Receipts were removed from the database, so their stored files can go once the transaction commits. */
public record ReceiptFilesRemovedEvent(List<String> objectKeys) {
}
