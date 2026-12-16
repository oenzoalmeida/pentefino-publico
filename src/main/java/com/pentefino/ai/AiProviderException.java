package com.pentefino.ai;

/** Erro do provedor de IA (chave ausente, falha de rede, resposta inválida). */
public class AiProviderException extends RuntimeException {
    private final String code;
    public AiProviderException(String code, String message) { super(message); this.code = code; }
    public String getCode() { return code; }
}
