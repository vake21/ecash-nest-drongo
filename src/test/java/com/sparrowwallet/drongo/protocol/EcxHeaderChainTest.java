package com.sparrowwallet.drongo.protocol;

import com.sparrowwallet.drongo.EcxParams;
import com.sparrowwallet.drongo.Network;
import com.sparrowwallet.drongo.Utils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.util.Arrays;

/** Validates every real ECX main chain header from the last pin, across the fork, to the tip when the resource was made (986,733). */
public class EcxHeaderChainTest {
    private static final int FIRST_HEIGHT = 963648;
    private static final int LAST_HEIGHT = 986733;

    @BeforeEach
    public void setUp() {
        Network.set(Network.MAINNET);
    }

    @AfterEach
    public void tearDown() {
        Network.set(null);
    }

    @Test
    public void testRealChain() throws IOException {
        byte[] headers = readHeaders();
        HeaderChainState state = Network.MAINNET.getHeaderCheckpoints().newChainState();
        Assertions.assertEquals(FIRST_HEIGHT - 1, state.getHeight());

        long previousBits = 0;
        int ecxRetargets = 0;
        for(int height = FIRST_HEIGHT; height <= LAST_HEIGHT; height++) {
            BlockHeader header = getHeader(headers, height);
            state.add(header);
            if(height > EcxParams.FORK_HEIGHT && header.getDifficultyTarget() != previousBits) {
                Assertions.assertEquals(0, height % EcxParams.RETARGET_INTERVAL);
                ecxRetargets++;
            }
            previousBits = header.getDifficultyTarget();
        }

        Assertions.assertEquals(LAST_HEIGHT, state.getHeight());
        Assertions.assertEquals((LAST_HEIGHT - EcxParams.FORK_HEIGHT) / EcxParams.RETARGET_INTERVAL, ecxRetargets);
        Assertions.assertEquals(EcxParams.FORK_BITS, getHeader(headers, EcxParams.FORK_HEIGHT).getDifficultyTarget());
    }

    @Test
    public void testForkBlockRequiresForkBits() throws IOException {
        byte[] headers = readHeaders();
        HeaderChainState state = walkTo(headers, EcxParams.FORK_HEIGHT - 1);
        byte[] raw = getRaw(headers, EcxParams.FORK_HEIGHT);
        //The target carried by the block before the fork, as a chain without the reset might continue
        System.arraycopy(getRaw(headers, EcxParams.FORK_HEIGHT - 1), 72, raw, 72, 4);
        VerificationException e = Assertions.assertThrows(VerificationException.class, () -> state.add(new BlockHeader(raw)));
        Assertions.assertTrue(e.getMessage().contains("has difficulty target"), e.getMessage());
    }

    @Test
    public void testRetargetMustBeApplied() throws IOException {
        byte[] headers = readHeaders();
        int height = EcxParams.FORK_HEIGHT + 2 * EcxParams.RETARGET_INTERVAL;
        HeaderChainState state = walkTo(headers, height - 1);
        byte[] raw = getRaw(headers, height);
        System.arraycopy(getRaw(headers, height - 1), 72, raw, 72, 4);
        VerificationException e = Assertions.assertThrows(VerificationException.class, () -> state.add(new BlockHeader(raw)));
        Assertions.assertTrue(e.getMessage().contains("has difficulty target"), e.getMessage());
    }

    @Test
    public void testDampenedRetarget() {
        long span = EcxParams.TARGET_TIMESPAN_SECS;
        Assertions.assertEquals(EcxParams.FORK_BITS, HeaderChainState.calculateEcxNextWorkRequired(EcxParams.FORK_BITS, 0, span));
        Assertions.assertEquals(HeaderChainState.calculateEcxNextWorkRequired(EcxParams.FORK_BITS, 0, span * 4),
                HeaderChainState.calculateEcxNextWorkRequired(EcxParams.FORK_BITS, 0, span * 100));
        Assertions.assertEquals(HeaderChainState.calculateEcxNextWorkRequired(EcxParams.FORK_BITS, 0, span / 4),
                HeaderChainState.calculateEcxNextWorkRequired(EcxParams.FORK_BITS, 0, 1));
        BigInteger slowest = Utils.decodeCompactBits(EcxParams.FORK_BITS).multiply(BigInteger.TEN).divide(BigInteger.valueOf(7));
        Assertions.assertEquals(Utils.encodeCompactBits(slowest), HeaderChainState.calculateEcxNextWorkRequired(EcxParams.FORK_BITS, 0, span * 4));
    }

    private static HeaderChainState walkTo(byte[] headers, int endHeight) {
        HeaderChainState state = Network.MAINNET.getHeaderCheckpoints().newChainState();
        for(int height = FIRST_HEIGHT; height <= endHeight; height++) {
            state.add(getHeader(headers, height));
        }

        return state;
    }

    private static byte[] readHeaders() throws IOException {
        try(InputStream inputStream = EcxHeaderChainTest.class.getResourceAsStream("/headers/ecx-from-963648.bin")) {
            byte[] headers = inputStream.readAllBytes();
            Assertions.assertEquals((LAST_HEIGHT - FIRST_HEIGHT + 1) * 80, headers.length);
            return headers;
        }
    }

    private static byte[] getRaw(byte[] headers, int height) {
        int offset = (height - FIRST_HEIGHT) * 80;
        return Arrays.copyOfRange(headers, offset, offset + 80);
    }

    private static BlockHeader getHeader(byte[] headers, int height) {
        return new BlockHeader(getRaw(headers, height));
    }
}
