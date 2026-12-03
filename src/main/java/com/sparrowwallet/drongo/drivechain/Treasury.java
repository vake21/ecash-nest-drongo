package com.sparrowwallet.drongo.drivechain;

import com.sparrowwallet.drongo.protocol.Transaction;
import com.sparrowwallet.drongo.protocol.TransactionOutput;

/**
 * The current treasury output of a sidechain (its CTIP), taken from the transaction that created it so that its value is committed to by the outpoint.
 */
public record Treasury(int slot, Transaction transaction, int index) {
    public Treasury {
        if(index < 0 || index >= transaction.getOutputs().size()) {
            throw new IllegalArgumentException("The treasury transaction has no output " + index);
        }
        if(Drivechain.getSlot(transaction.getOutputs().get(index).getScript()).orElse(-1) != slot) {
            throw new IllegalArgumentException("Output " + index + " of the treasury transaction is not the treasury of sidechain " + slot);
        }
    }

    public TransactionOutput getOutput() {
        return transaction.getOutputs().get(index);
    }

    public long getValue() {
        return getOutput().getValue();
    }
}
