package com.ifpr.backend.model;

public enum TipoTransacao {
    RECEITA,
    DESPESA;

    @com.fasterxml.jackson.annotation.JsonCreator
    public static TipoTransacao parse(String value) {
        return switch (value) {
            case "RECEITA", "INCOME" -> RECEITA;
            case "DESPESA", "EXPENSE" -> DESPESA;
            default -> throw new IllegalArgumentException("Tipo inválido");
        };
    }
}
