package com.leo.cse.backend.profile;

public class UnsupportedProfileFormatException extends Exception {
    private final ProfileFormat format;

    public UnsupportedProfileFormatException(ProfileFormat format, String message) {
        super(message);
        this.format = format;
    }

    public ProfileFormat getFormat() {
        return format;
    }
}
