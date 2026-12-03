package com.sparrowwallet.drongo;

/**
 * Consensus parameters of the ECX main chain that differ from the rules this library was written for, from the ECX node's
 * kernel/chainparams.cpp, consensus/params.h and pow.cpp (ecash-v1.2.0-core32.1).
 */
public final class EcxParams {
    /** The first block under the ECX rules. A multiple of both retarget intervals. */
    public static final int FORK_HEIGHT = 973728;

    /** The compact target the block at FORK_HEIGHT must carry. */
    public static final long FORK_BITS = 0x1901a6e1L;

    /** Blocks between retargets from FORK_HEIGHT. */
    public static final int RETARGET_INTERVAL = 288;

    /** Target time of one retarget interval, in seconds. */
    public static final long TARGET_TIMESPAN_SECS = RETARGET_INTERVAL * 600L;

    private EcxParams() {}

    /** Whether the ECX rules apply to the block at this height. Regtest does not fork. */
    public static boolean isActive(int height) {
        return Network.get() == Network.MAINNET && height >= FORK_HEIGHT;
    }
}
