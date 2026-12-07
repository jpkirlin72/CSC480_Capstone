package io.github.jpkirlin72.csc480.deli;

import org.springframework.http.HttpStatus;

final class ApiFault extends RuntimeException {
    final HttpStatus status;

    ApiFault(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    static ApiFault bad(String message) { return new ApiFault(HttpStatus.BAD_REQUEST, message); }
    static ApiFault conflict(String message) { return new ApiFault(HttpStatus.CONFLICT, message); }
    static ApiFault missing(String message) { return new ApiFault(HttpStatus.NOT_FOUND, message); }
}
