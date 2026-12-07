package io.github.jpkirlin72.csc480.deli.exception;

import org.springframework.http.HttpStatus;

public final class ApiFault extends RuntimeException {
    private final HttpStatus status;

    public ApiFault(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() { return status; }

    public static ApiFault bad(String message) { return new ApiFault(HttpStatus.BAD_REQUEST, message); }
    public static ApiFault conflict(String message) { return new ApiFault(HttpStatus.CONFLICT, message); }
    public static ApiFault missing(String message) { return new ApiFault(HttpStatus.NOT_FOUND, message); }
}
