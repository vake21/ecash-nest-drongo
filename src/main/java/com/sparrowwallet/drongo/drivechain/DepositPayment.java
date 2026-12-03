package com.sparrowwallet.drongo.drivechain;

import com.sparrowwallet.drongo.wallet.Payment;

/**
 * A payment into a sidechain's treasury. The amount is what is deposited, while the treasury output it creates also carries the previous treasury's value.
 */
public class DepositPayment extends Payment {
    private final DepositAddress depositAddress;
    private final Treasury treasury;

    /**
     * @param treasury the current treasury, or null if this is the first deposit to the sidechain
     */
    public DepositPayment(DepositAddress depositAddress, Treasury treasury, long amount, boolean sendMax) {
        super(new TreasuryAddress(depositAddress.slot()), "Deposit to " + Drivechain.getName(depositAddress.slot()), amount, sendMax);
        if(treasury != null && treasury.slot() != depositAddress.slot()) {
            throw new IllegalArgumentException("The treasury is for a different sidechain");
        }

        this.depositAddress = depositAddress;
        this.treasury = treasury;
    }

    public DepositAddress getDepositAddress() {
        return depositAddress;
    }

    public Treasury getTreasury() {
        return treasury;
    }

    public long getTreasuryValue() {
        return Math.addExact(treasury == null ? 0L : treasury.getValue(), getAmount());
    }
}
