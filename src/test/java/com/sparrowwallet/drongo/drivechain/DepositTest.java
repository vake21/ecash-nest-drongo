package com.sparrowwallet.drongo.drivechain;

import com.sparrowwallet.drongo.KeyPurpose;
import com.sparrowwallet.drongo.Utils;
import com.sparrowwallet.drongo.policy.Policy;
import com.sparrowwallet.drongo.policy.PolicyType;
import com.sparrowwallet.drongo.protocol.*;
import com.sparrowwallet.drongo.psbt.PSBT;
import com.sparrowwallet.drongo.psbt.PSBTInput;
import com.sparrowwallet.drongo.wallet.*;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.*;

public class DepositTest {
    private static final String ADDRESS = "22uFwvbDDPjiAPuAZozRGjX5Nst6";
    private static final long TREASURY_VALUE = 3_383_363_020L;

    @Test
    public void depositAddress() {
        DepositAddress address = new DepositAddress(9, ADDRESS);
        Assertions.assertEquals(address, DepositAddress.fromString(" " + address + "\n"));
        Assertions.assertEquals("s9_" + ADDRESS + "_" + Utils.bytesToHex(Arrays.copyOf(Sha256Hash.hash(("s9_" + ADDRESS + "_").getBytes()), 3)), address.toString());
        //A sidechain address may itself contain an underscore or colon
        DepositAddress odd = new DepositAddress(88, "spot:a_b");
        Assertions.assertEquals(odd, DepositAddress.fromString(odd.toString()));

        String text = address.toString();
        for(String bad : List.of("", ADDRESS, "s9_" + ADDRESS, text.replace("22uF", "22uE"), text.replace("s9_", "s8_"), text.replace("s9_", "s09_"),
                text.substring(0, text.length() - 1), "s256_" + ADDRESS + "_000000", "s9__000000", text + "0")) {
            Assertions.assertThrows(IllegalArgumentException.class, () -> DepositAddress.fromString(bad), bad);
        }
    }

    @Test
    public void treasuryScript() {
        Assertions.assertEquals("b7010951", Utils.bytesToHex(Drivechain.getTreasuryScript(9).getProgram()));
        for(int slot : new int[] {0, 9, 127, 128, 255}) {
            Assertions.assertEquals(slot, Drivechain.getSlot(new Script(Drivechain.getTreasuryScript(slot).getProgram())).getAsInt());
        }
        for(String other : List.of("", "b40109 51".replace(" ", ""), "b7010952", "b701095151", "b7020951", "6a010951")) {
            Assertions.assertFalse(Drivechain.isTreasury(new Script(Utils.hexToBytes(other))), other);
        }
        Transaction transaction = treasury(9).transaction();
        Assertions.assertThrows(IllegalArgumentException.class, () -> new Treasury(8, transaction, 1));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new Treasury(9, transaction, 0));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new Treasury(9, transaction, 2));
    }

    @Test
    public void deposits() throws Exception {
        for(ScriptType scriptType : List.of(ScriptType.P2WPKH, ScriptType.P2TR, ScriptType.P2SH_P2WPKH, ScriptType.P2PKH)) {
            for(int i = 0; i < 20; i++) {
                assertDeposit(wallet(scriptType, PolicyType.SINGLE_HD, 1, 1_000_000L), 500_000L, false, treasury(9));
            }
            assertDeposit(wallet(scriptType, PolicyType.SINGLE_HD, 1, 300_000L, 400_000L, 250_000L), 800_000L, false, treasury(9));
            assertDeposit(wallet(scriptType, PolicyType.SINGLE_HD, 1, 300_000L, 400_000L), 1_000L, true, treasury(9));
            assertDeposit(wallet(scriptType, PolicyType.SINGLE_HD, 1, 1_000_000L), 500_000L, false, null);
        }
        assertDeposit(wallet(ScriptType.P2WSH, PolicyType.MULTI_HD, 3, 1_000_000L, 1_000_000L), 1_500_000L, false, treasury(9));
    }

    @Test
    public void insufficientFunds() throws Exception {
        for(long amount = 990_000L; amount <= 1_000_000L; amount += 500) {
            try {
                assertDeposit(wallet(ScriptType.P2WPKH, PolicyType.SINGLE_HD, 1, 600_000L, 400_000L), amount, false, treasury(9));
            } catch(InsufficientFundsException e) {
                Assertions.assertTrue(amount > 996_000L, "refused " + amount);
            }
        }
        Assertions.assertThrows(InsufficientFundsException.class, () -> create(wallet(ScriptType.P2WPKH, PolicyType.SINGLE_HD, 1, 1_000_000L), 1_000_000L, false, treasury(9)));
    }

    @Test
    public void mustBeTheOnlyPayment() {
        DepositPayment deposit = new DepositPayment(new DepositAddress(9, ADDRESS), treasury(9), 1000L, false);
        Assertions.assertThrows(IllegalArgumentException.class, () -> params(List.of(deposit, deposit), List.of(new byte[1])));
        Assertions.assertThrows(IllegalArgumentException.class, () -> params(List.of(deposit), List.of()));
        Assertions.assertThrows(IllegalArgumentException.class, () -> params(List.of(deposit), List.of(new byte[1], new byte[1])));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new DepositPayment(new DepositAddress(8, ADDRESS), treasury(9), 1000L, false));
    }

    private static TransactionParameters params(List<Payment> payments, List<byte[]> opReturns) {
        return new TransactionParameters(List.of(), List.of(), payments, opReturns, Set.of(), 5d, 1d, 1d, null, 800006, false, true, false);
    }

    private static WalletTransaction create(Wallet wallet, long amount, boolean sendMax, Treasury treasury) throws InsufficientFundsException {
        DepositPayment payment = new DepositPayment(new DepositAddress(9, ADDRESS), treasury, amount, sendMax);
        List<UtxoSelector> selectors = sendMax ? List.of(new MaxUtxoSelector()) : List.of(new PriorityUtxoSelector(800006));
        return wallet.createWalletTransaction(TransactionParameters.forDeposit(payment, selectors, List.of(), 5d, 1d, 1d, 800006, false, true));
    }

    private static void assertDeposit(Wallet wallet, long amount, boolean sendMax, Treasury treasury) throws Exception {
        WalletTransaction walletTransaction = create(wallet, amount, sendMax, treasury);
        long deposited = walletTransaction.getPayments().getFirst().getAmount();
        long old = treasury == null ? 0L : treasury.getValue();
        PSBT psbt = walletTransaction.createPSBT();
        Assertions.assertTrue(wallet.canSignAllInputs(psbt));
        Assertions.assertFalse(psbt.isSigned());
        Assertions.assertFalse(psbt.hasSignatures());

        //Sign a round tripped copy, as an external signer would, and combine it
        PSBT signer = PSBT.fromString(psbt.toString());
        wallet.sign(signer);
        signer = PSBT.fromString(signer.toString());
        psbt.verifyCombinedSignatures(signer);
        psbt.combine(signer);
        Assertions.assertTrue(psbt.isSigned());
        wallet.finalise(psbt);
        Assertions.assertTrue(psbt.isFinalized());

        Transaction tx = new Transaction(PSBT.fromString(psbt.toString()).extractTransaction().bitcoinSerialize());
        Assertions.assertTrue(Drivechain.isDeposit(tx));
        Assertions.assertEquals("b7010951", Utils.bytesToHex(tx.getOutputs().get(0).getScriptBytes()));
        Assertions.assertEquals(old + deposited, tx.getOutputs().get(0).getValue());
        Assertions.assertEquals("6a1c" + Utils.bytesToHex(ADDRESS.getBytes()), Utils.bytesToHex(tx.getOutputs().get(1).getScriptBytes()));
        Assertions.assertTrue(tx.getOutputs().size() <= 3);
        if(!sendMax) {
            Assertions.assertEquals(amount, deposited);
        } else {
            Assertions.assertEquals(2, tx.getOutputs().size());
        }

        int walletInputs = walletTransaction.getSelectedUtxos().size();
        Assertions.assertEquals(walletInputs + (treasury == null ? 0 : 1), tx.getInputs().size());
        if(treasury != null) {
            TransactionInput input = tx.getInputs().getLast();
            Assertions.assertEquals(treasury.transaction().getTxId(), input.getOutpoint().getHash());
            Assertions.assertEquals(treasury.index(), input.getOutpoint().getIndex());
            Assertions.assertEquals(0, input.getScriptBytes().length);
            Assertions.assertTrue(input.getWitness() == null || input.getWitness().getPushes().isEmpty());
        }

        long in = old + walletTransaction.getSelectedUtxos().keySet().stream().mapToLong(BlockTransactionHashIndex::getValue).sum();
        long fee = in - tx.getOutputs().stream().mapToLong(TransactionOutput::getValue).sum();
        Assertions.assertEquals(walletTransaction.getFee(), fee);
        double rate = fee / tx.getVirtualSize();
        Assertions.assertTrue(rate >= 4.95 && (rate < 5.3 || tx.getOutputs().size() == 2), "fee rate " + rate + " for " + wallet.getScriptType());

        Map<Sha256Hash, Transaction> parents = new HashMap<>();
        wallet.getTransactions().forEach((hash, blockTx) -> parents.put(hash, blockTx.getTransaction()));
        if(treasury != null) {
            parents.put(treasury.transaction().getTxId(), treasury.transaction());
        }
        Assertions.assertTrue(wallet.getUnsignedInputs(tx, parents::get).isEmpty());
        for(PSBTInput input : psbt.getPsbtInputs()) {
            Assertions.assertTrue(input.isFinalized());
        }
    }

    private static Treasury treasury(int slot) {
        Transaction transaction = new Transaction();
        transaction.setVersion(2);
        transaction.addInput(Sha256Hash.ZERO_HASH, 7, new Script(new byte[0]));
        transaction.addOutput(1234L, ScriptType.P2WPKH.getOutputScript(new byte[20]));
        transaction.addOutput(TREASURY_VALUE, Drivechain.getTreasuryScript(slot));
        return new Treasury(slot, new Transaction(transaction.bitcoinSerialize()), 1);
    }

    private static Wallet wallet(ScriptType scriptType, PolicyType policyType, int keys, long... utxos) throws MnemonicException {
        Wallet wallet = new Wallet();
        wallet.setPolicyType(policyType);
        wallet.setScriptType(scriptType);
        for(int i = 0; i < keys; i++) {
            DeterministicSeed seed = new DeterministicSeed(Utils.hexToBytes(String.format("%032x", i + 1)), "", 0);
            Keystore keystore = Keystore.fromSeed(seed, policyType, scriptType.getDefaultDerivation());
            keystore.setLabel("Keystore " + (i + 1));
            wallet.getKeystores().add(keystore);
        }
        wallet.setDefaultPolicy(Policy.getPolicy(policyType, scriptType, wallet.getKeystores(), keys > 1 ? 2 : null));
        wallet.setStoredBlockHeight(800006);
        wallet.getNode(KeyPurpose.RECEIVE).fillToIndex(utxos.length);
        wallet.getNode(KeyPurpose.CHANGE).fillToIndex(5);

        Iterator<WalletNode> nodes = wallet.getNode(KeyPurpose.RECEIVE).getChildren().iterator();
        Map<Sha256Hash, BlockTransaction> transactions = new HashMap<>();
        for(int i = 0; i < utxos.length; i++) {
            WalletNode node = nodes.next();
            Transaction funding = new Transaction();
            funding.addInput(Sha256Hash.ZERO_HASH, i, new Script(new byte[0]));
            funding.addOutput(utxos[i], wallet.getAddress(node));
            transactions.put(funding.getTxId(), new BlockTransaction(funding.getTxId(), 800000, new Date(), 0L, funding));
            node.getTransactionOutputs().add(new BlockTransactionHashIndex(funding.getTxId(), 800000, new Date(), 0L, 0, utxos[i]));
        }
        wallet.updateTransactions(transactions);
        return wallet;
    }
}
