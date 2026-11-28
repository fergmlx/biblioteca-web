package com.biblioteca.backend.servlet;

final class PortalError extends RuntimeException {
    final int status;

    PortalError(int status, String message) {
        super(message);
        this.status = status;
    }

    static void require(boolean condition, int status, String message) {
        if (!condition) throw new PortalError(status, message);
    }
}
