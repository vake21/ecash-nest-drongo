// Modified from the original for Swamp Wallet, 2026. See NOTICE.
package com.sparrowwallet.drongo.wallet;

import com.sparrowwallet.drongo.address.Address;
import com.sparrowwallet.drongo.drivechain.DepositPayment;
import com.sparrowwallet.drongo.protocol.Transaction;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public record TransactionParameters(List<UtxoSelector> utxoSelectors, List<TxoFilter> txoFilters, List<Payment> payments, List<byte[]> opReturns,
                                    Set<WalletNode> excludedChangeNodes, double feeRate, double longTermFeeRate, double minRelayFeeRate, Long fee,
                                    Integer currentBlockHeight, boolean groupByAddress, boolean includeMempoolOutputs, boolean allowRbf) {

    public TransactionParameters {
        if(payments.stream().anyMatch(payment -> payment instanceof DepositPayment) && (payments.size() != 1 || opReturns.size() != 1)) {
            //The OP_RETURN must directly follow the treasury output
            throw new IllegalArgumentException("A drivechain deposit must be the only payment, with a single OP_RETURN");
        }
    }

    public static TransactionParameters forDeposit(DepositPayment payment, List<UtxoSelector> utxoSelectors, List<TxoFilter> txoFilters, double feeRate, double longTermFeeRate,
                                                   double minRelayFeeRate, Integer currentBlockHeight, boolean groupByAddress, boolean includeMempoolOutputs) {
        return new TransactionParameters(utxoSelectors, txoFilters, List.of(payment), List.of(payment.getDepositAddress().getPayload()), Set.of(), feeRate, longTermFeeRate,
                minRelayFeeRate, null, currentBlockHeight, groupByAddress, includeMempoolOutputs, false);
    }

    public DepositPayment getDepositPayment() {
        return !payments.isEmpty() && payments.getFirst() instanceof DepositPayment depositPayment ? depositPayment : null;
    }

    public boolean containsSendMaxPayment() {
        return payments.stream().anyMatch(Payment::isSendMax);
    }

    public Optional<Payment> getFirstSendMaxPayment() {
        return payments.stream().filter(Payment::isSendMax).findFirst();
    }

    public List<Address> getPaymentAddresses() {
        return payments.stream().map(Payment::getAddress).toList();
    }

    public long getTotalPaymentAmount() {
        return payments.stream().mapToLong(Payment::getAmount).sum();
    }

    public long getTotalPaymentAmountLessExcluded(Payment excludedPayment) {
        return payments.stream().filter(payment -> !excludedPayment.equals(payment)).mapToLong(Payment::getAmount).sum();
    }

    public boolean isMinRelayRate() {
        return ((feeRate == minRelayFeeRate && minRelayFeeRate > 0d) || feeRate == Transaction.DEFAULT_MIN_RELAY_FEE) && fee == null;
    }

    public long getRequiredFeeAmount(double virtualSize) {
        return fee == null ? (long)Math.floor(feeRate * virtualSize) : fee;
    }
}
