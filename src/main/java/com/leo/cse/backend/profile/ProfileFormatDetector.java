package com.leo.cse.backend.profile;

import com.leo.cse.backend.cbor.CborCodec;
import com.leo.cse.backend.cbor.CborException;
import com.leo.cse.backend.cbor.CborValue;
import com.leo.cse.backend.profile.model.NormalProfile;
import com.leo.cse.backend.profile.model.PlusProfile;
import com.leo.cse.backend.profile.model.Profile;

import java.nio.charset.StandardCharsets;

/**
 * Detects the save format by content only. File names are deliberately not
 * trusted: the 2026 update still writes "Profile.dat" with the legacy header
 * bytes, but with a completely different layout.
 */
public final class ProfileFormatDetector {
    private static final byte[] HEADER = Profile.DEFAULT_HEADER.getBytes(StandardCharsets.US_ASCII);
    private static final byte[] FLAG_HEADER = Profile.DEFAULT_FLAGH.getBytes(StandardCharsets.US_ASCII);

    private static final int LEGACY_FLAG_HEADER_PTR = 0x218;
    private static final int KAGE_BINARY_FLAG_HEADER_PTR = 0x27C;
    private static final int KAGE_FILE_LENGTH = 0x20FB0;
    private static final int KAGE_SINGLE_SLOT_LENGTH = 0x680;

    private ProfileFormatDetector() {
    }

    public static ProfileFormat detect(byte[] data) {
        if (data == null || data.length == 0) {
            return ProfileFormat.UNKNOWN;
        }

        // CBOR maps start with major type 5 (0xA0..0xBF).
        final int first = data[0] & 0xFF;
        if ((first & 0xE0) == 0xA0) {
            final CborValue root;
            try {
                root = CborCodec.decode(data);
            } catch (CborException e) {
                return ProfileFormat.UNKNOWN;
            }
            if (root.isMap()) {
                if (root.has("options")) {
                    return ProfileFormat.KAGE_GLOBAL;
                }
                if (root.has("code") && root.has("stage") && root.has("flags")) {
                    return ProfileFormat.KAGE_SAVE;
                }
            }
            return ProfileFormat.UNKNOWN;
        }

        final boolean hasLegacyFlagHeader = hasAnyLegacyFlagHeader(data);
        final boolean hasKageFlagHeader = matchesAt(data, KAGE_BINARY_FLAG_HEADER_PTR, FLAG_HEADER);

        // The 2026 binary files store FLAG at 0x27C. The container and the
        // compact single slot have known sizes, which must be checked before
        // the size-based legacy fallback.
        if (data.length == KAGE_FILE_LENGTH) {
            return ProfileFormat.KAGE_BINARY;
        }
        if (data.length == KAGE_SINGLE_SLOT_LENGTH && !hasLegacyFlagHeader) {
            return ProfileFormat.KAGE_BINARY_SLOT;
        }
        if (hasKageFlagHeader && !hasLegacyFlagHeader) {
            return ProfileFormat.KAGE_BINARY;
        }

        // Legacy plus profiles can have slot 0 deleted (its whole 0x620-byte
        // section zeroed), so the header is not necessarily at offset 0. The
        // exact legacy sizes are enough to recognize such files.
        if (data.length == PlusProfile.FILE_LENGTH) {
            return ProfileFormat.LEGACY_PLUS;
        }
        if (data.length == NormalProfile.FILE_LENGTH) {
            return ProfileFormat.FREEWARE;
        }

        final boolean hasLegacyHeader = hasAnyLegacySlotHeader(data);
        if (hasLegacyHeader || hasLegacyFlagHeader) {
            if (data.length >= PlusProfile.FILE_LENGTH) {
                return ProfileFormat.LEGACY_PLUS;
            }
            if (data.length >= NormalProfile.FILE_LENGTH) {
                return ProfileFormat.FREEWARE;
            }
        }

        return ProfileFormat.UNKNOWN;
    }

    private static boolean hasAnyLegacyFlagHeader(byte[] data) {
        if (matchesAt(data, LEGACY_FLAG_HEADER_PTR, FLAG_HEADER)) {
            return true;
        }
        for (int slot = 1; slot < 6; slot++) {
            final int base = slot * PlusProfile.SECTION_LENGTH;
            if (matchesAt(data, base + LEGACY_FLAG_HEADER_PTR, FLAG_HEADER)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAnyLegacySlotHeader(byte[] data) {
        if (startsWith(data, HEADER)) {
            return true;
        }
        for (int slot = 1; slot < 6; slot++) {
            if (matchesAt(data, slot * PlusProfile.SECTION_LENGTH, HEADER)) {
                return true;
            }
        }
        return false;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean matchesAt(byte[] data, int offset, byte[] expected) {
        if (offset < 0 || data.length - offset < expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if (data[offset + i] != expected[i]) {
                return false;
            }
        }
        return true;
    }
}
