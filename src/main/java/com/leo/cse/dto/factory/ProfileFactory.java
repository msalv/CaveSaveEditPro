package com.leo.cse.dto.factory;

import com.leo.cse.backend.profile.ProfileFormat;
import com.leo.cse.backend.profile.ProfileFormatDetector;
import com.leo.cse.backend.profile.UnsupportedProfileFormatException;
import com.leo.cse.backend.profile.exceptions.ProfileFieldException;
import com.leo.cse.backend.profile.model.KageGlobalSaveData;
import com.leo.cse.backend.profile.model.KageProfile;
import com.leo.cse.backend.profile.model.NormalProfile;
import com.leo.cse.backend.profile.model.PlusProfile;
import com.leo.cse.backend.profile.model.Profile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

public class ProfileFactory {
    private ProfileFactory() {
    }

    /**
     * Detects the format and rejects unsupported files with a readable message.
     */
    public static ProfileFormat detectFormat(File file) throws IOException, UnsupportedProfileFormatException {
        return detectFormat(Files.readAllBytes(file.toPath()));
    }

    public static ProfileFormat detectFormat(byte[] data) throws UnsupportedProfileFormatException {
        final ProfileFormat format = ProfileFormatDetector.detect(data);
        requireSupported(format);
        return format;
    }

    private static void requireSupported(ProfileFormat format) throws UnsupportedProfileFormatException {
        if (format == ProfileFormat.KAGE_BINARY_SLOT) {
            throw new UnsupportedProfileFormatException(format,
                    "This save slot uses the Cave Story+ (2026) binary slot format.\n"
                            + "It was converted from a save made in an older Cave Story+ version and is not a CBOR save.\n"
                            + "The binary slot format is not supported and cannot be edited safely.");
        }
        if (format == ProfileFormat.KAGE_BINARY) {
            throw new UnsupportedProfileFormatException(format,
                    "This file is the Cave Story+ (2026) binary compatibility container (Profile.dat).\n"
                            + "It is not a Cave Story (freeware) or Cave Story+ (2011) save and cannot be edited safely.\n"
                            + "Open the CBOR save slot file (Profile-<Mode>-<slot>.dat) instead; "
                            + "the new Profile.dat is a compatibility file.");
        }
        if (!format.isSupported()) {
            throw new UnsupportedProfileFormatException(format,
                    "The file is not a recognized Cave Story (freeware), Cave Story+ (2011), or Cave Story+ (2026) save.");
        }
    }

    public static Profile fromFile(File file) throws IOException, ProfileFieldException, UnsupportedProfileFormatException {
        return fromBytes(Files.readAllBytes(file.toPath()));
    }

    /**
     * Parses already-read file contents. The caller can detect the format and
     * pass the same byte array to a background loader without reading the file
     * again.
     */
    public static Profile fromBytes(byte[] data) throws ProfileFieldException, UnsupportedProfileFormatException {
        return fromBytes(data, detectFormat(data));
    }

    /**
     * Parses bytes when the format was already detected, avoiding a second
     * detection pass.
     */
    public static Profile fromBytes(byte[] data, ProfileFormat format) throws ProfileFieldException, UnsupportedProfileFormatException {
        final Profile profile;
        switch (format) {
            case KAGE_SAVE:
                profile = new KageProfile(data);
                break;
            case KAGE_GLOBAL:
                profile = new KageGlobalSaveData(data);
                break;
            case LEGACY_PLUS:
                profile = new PlusProfile(data);
                break;
            case FREEWARE:
                profile = new NormalProfile(data);
                break;
            default:
                throw new UnsupportedProfileFormatException(format,
                        "The file is not a recognized Cave Story save.");
        }

        return profile;
    }
}
