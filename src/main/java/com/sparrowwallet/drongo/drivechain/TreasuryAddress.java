package com.sparrowwallet.drongo.drivechain;

import com.sparrowwallet.drongo.Network;
import com.sparrowwallet.drongo.address.Address;
import com.sparrowwallet.drongo.protocol.Script;
import com.sparrowwallet.drongo.protocol.ScriptType;

/**
 * Stands in for an address so that a deposit can be built as a payment. There is no text form of a treasury.
 */
public class TreasuryAddress extends Address {
    private final int slot;

    public TreasuryAddress(int slot) {
        super(Drivechain.getTreasuryScript(slot).getProgram());
        this.slot = slot;
    }

    public int getSlot() {
        return slot;
    }

    @Override
    public int getVersion(Network network) {
        return 0;
    }

    @Override
    public String getAddress(Network network) {
        return Drivechain.getName(slot) + " sidechain";
    }

    @Override
    public ScriptType getScriptType() {
        return null;
    }

    @Override
    public Script getOutputScript() {
        return Drivechain.getTreasuryScript(slot);
    }

    @Override
    public String getOutputScriptDataType() {
        return "Sidechain";
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof TreasuryAddress other && other.slot == slot;
    }

    @Override
    public int hashCode() {
        return slot;
    }
}
