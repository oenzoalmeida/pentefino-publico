package com.pentefino.audit;

/** Lançada quando um usuário com e-mail ainda não verificado tenta enviar um documento. */
public class EmailNotVerifiedException extends RuntimeException {
    public EmailNotVerifiedException() { super("E-mail ainda não verificado"); }
}
