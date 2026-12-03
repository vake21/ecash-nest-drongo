package com.sparrowwallet.drongo.drivechain;

import com.sparrowwallet.drongo.protocol.Script;
import com.sparrowwallet.drongo.protocol.ScriptOpCodes;
import com.sparrowwallet.drongo.protocol.Transaction;
import com.sparrowwallet.drongo.protocol.TransactionOutput;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/**
 * ECX drivechain (BIP300) treasuries. A treasury is the single output OP_DRIVECHAIN OP_PUSHBYTES_1 slot OP_TRUE, which needs no signature to spend.
 * The enforcer allows it to be spent only by a deposit, which increases its value, or by a withdrawal bundle that miners have approved.
 */
public class Drivechain {
    public static final int OP_DRIVECHAIN = 0xb7;
    private static final int OP_PUSHBYTES_1 = 0x01;
    private static final int OP_TRUE = 0x51;

    public static final int MAX_DEPOSIT_ADDRESS_LENGTH = 75;

    private static final Map<Integer, String> NAMES = Map.of(8, "Solana", 9, "Thunder", 24, "Elements+", 46, "Flush", 47, "Shuttle",
            88, "Sidepot", 98, "zSide", 130, "FreeBank", 131, "Tally");

    //Labels an address given to a sidechain, which is not seen to be used until the withdrawal is paid weeks later
    public static final String WITHDRAWAL_LABEL = "Sidechain withdrawal";

    private Drivechain() {
    }

    public static Script getTreasuryScript(int slot) {
        if(slot < 0 || slot > 255) {
            throw new IllegalArgumentException("Invalid sidechain slot " + slot);
        }

        return new Script(new byte[] {(byte)OP_DRIVECHAIN, OP_PUSHBYTES_1, (byte)slot, OP_TRUE});
    }

    public static OptionalInt getSlot(Script script) {
        byte[] program = script == null ? null : script.getProgram();
        if(program != null && program.length == 4 && (program[0] & 0xff) == OP_DRIVECHAIN && program[1] == OP_PUSHBYTES_1 && program[3] == OP_TRUE) {
            return OptionalInt.of(program[2] & 0xff);
        }

        return OptionalInt.empty();
    }

    public static boolean isTreasury(Script script) {
        return getSlot(script).isPresent();
    }

    public static boolean isWithdrawalLabel(String label) {
        return label != null && label.startsWith(WITHDRAWAL_LABEL);
    }

    public static String getName(int slot) {
        return NAMES.getOrDefault(slot, "Slot " + slot);
    }

    /**
     * @return true if the transaction has a treasury output followed directly by an OP_RETURN, as a deposit must
     */
    public static boolean isDeposit(Transaction transaction) {
        List<TransactionOutput> outputs = transaction.getOutputs();
        for(int i = 0; i + 1 < outputs.size(); i++) {
            byte[] next = outputs.get(i + 1).getScriptBytes();
            if(isTreasury(outputs.get(i).getScript()) && next.length > 0 && (next[0] & 0xff) == ScriptOpCodes.OP_RETURN) {
                return true;
            }
        }

        return false;
    }
}
