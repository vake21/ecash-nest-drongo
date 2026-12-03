package com.sparrowwallet.drongo.drivechain;

import com.sparrowwallet.drongo.Utils;
import com.sparrowwallet.drongo.protocol.Sha256Hash;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A sidechain deposit address in the form s[slot]_[address]_[checksum], the checksum being the first three bytes of the SHA256 of everything up to and
 * including the second underscore. Only the sidechain's own address is written to the chain.
 */
public record DepositAddress(int slot, String address) {
    private static final Pattern PATTERN = Pattern.compile("s(0|[1-9][0-9]{0,2})_([\\x21-\\x7e]+)_([0-9a-fA-F]{6})");

    public DepositAddress {
        if(slot < 0 || slot > 255) {
            throw new IllegalArgumentException("Invalid sidechain slot " + slot);
        }
        if(address.isEmpty() || address.length() > Drivechain.MAX_DEPOSIT_ADDRESS_LENGTH) {
            throw new IllegalArgumentException("The sidechain address must be between 1 and " + Drivechain.MAX_DEPOSIT_ADDRESS_LENGTH + " characters");
        }
    }

    public static DepositAddress fromString(String text) {
        Matcher matcher = PATTERN.matcher(text.trim());
        if(!matcher.matches()) {
            throw new IllegalArgumentException("Not a deposit address. It looks like s9_address_checksum, and is shown by the sidechain's own wallet when making a deposit.");
        }

        DepositAddress depositAddress = new DepositAddress(Integer.parseInt(matcher.group(1)), matcher.group(2));
        if(!depositAddress.getChecksum().equalsIgnoreCase(matcher.group(3))) {
            throw new IllegalArgumentException("The checksum of this deposit address does not match. Check it was copied in full.");
        }

        return depositAddress;
    }

    private String getPrefix() {
        return "s" + slot + "_" + address + "_";
    }

    public String getChecksum() {
        return Utils.bytesToHex(Arrays.copyOf(Sha256Hash.hash(getPrefix().getBytes(StandardCharsets.UTF_8)), 3));
    }

    public byte[] getPayload() {
        return address.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public String toString() {
        return getPrefix() + getChecksum();
    }
}
