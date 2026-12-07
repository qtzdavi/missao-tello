package tello.relatorio;

/** Resultado de cada linha do relatório. */
public enum ResultadoRegistro {
    OK("OK"),
    ERRO("ERRO"),
    NAO_CONFIRMADA("NÃO CONFIRMADA"),
    RECUSADA("RECUSADA"),
    CANCELADA("CANCELADA"),
    INFO("INFO");

    private final String rotulo;

    ResultadoRegistro(String rotulo) {
        this.rotulo = rotulo;
    }

    @Override
    public String toString() {
        return rotulo;
    }
}
