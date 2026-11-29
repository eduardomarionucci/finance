package com.ifpr.backend.exceptions;

public class InvalidResetTokenException extends RuntimeException {
    public InvalidResetTokenException() {
        super("Token inválido, expirado ou já utilizado. Solicite uma nova recuperação.");
    }
}
