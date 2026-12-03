package com.sparrowwallet.drongo.drivechain;

import com.sparrowwallet.drongo.KeyPurpose;
import com.sparrowwallet.drongo.policy.Policy;
import com.sparrowwallet.drongo.policy.PolicyType;
import com.sparrowwallet.drongo.protocol.ScriptType;
import com.sparrowwallet.drongo.wallet.*;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class WithdrawalAddressTest {
    @Test
    public void reservedAddressesAreNotFresh() throws Exception {
        Wallet wallet = new Wallet();
        wallet.setPolicyType(PolicyType.SINGLE_HD);
        wallet.setScriptType(ScriptType.P2WPKH);
        wallet.getKeystores().add(Keystore.fromSeed(new DeterministicSeed(new byte[16], "", 0), PolicyType.SINGLE_HD, ScriptType.P2WPKH.getDefaultDerivation()));
        wallet.setDefaultPolicy(Policy.getPolicy(PolicyType.SINGLE_HD, ScriptType.P2WPKH, wallet.getKeystores(), null));

        WalletNode first = wallet.getFreshNode(KeyPurpose.RECEIVE);
        Assertions.assertEquals(0, first.getIndex());
        first.setLabel("From a friend");
        Assertions.assertEquals(0, wallet.getFreshNode(KeyPurpose.RECEIVE).getIndex());
        first.setLabel(Drivechain.WITHDRAWAL_LABEL);
        Assertions.assertEquals(1, wallet.getFreshNode(KeyPurpose.RECEIVE).getIndex());
        wallet.getFreshNode(KeyPurpose.RECEIVE, first).setLabel(Drivechain.WITHDRAWAL_LABEL + " from Thunder");
        Assertions.assertEquals(2, wallet.getFreshNode(KeyPurpose.RECEIVE, first).getIndex());
        Assertions.assertEquals(0, wallet.getFreshNode(KeyPurpose.CHANGE).getIndex());

        //Past the addresses already derived
        int size = wallet.getNode(KeyPurpose.RECEIVE).getChildren().size();
        wallet.getNode(KeyPurpose.RECEIVE).getChildren().forEach(node -> node.setLabel(Drivechain.WITHDRAWAL_LABEL));
        Assertions.assertEquals(size, wallet.getFreshNode(KeyPurpose.RECEIVE).getIndex());

        first.setLabel("");
        Assertions.assertEquals(0, wallet.getFreshNode(KeyPurpose.RECEIVE).getIndex());
    }
}
