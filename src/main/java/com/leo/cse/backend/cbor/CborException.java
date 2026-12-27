package com.leo.cse.backend.cbor;

public class CborException extends Exception {
    public CborException(String message) {
        super(message);
    }

    public CborException(String message, Throwable cause) {
        super(message, cause);
    }
}
