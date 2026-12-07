package tello.missao;

import tello.relatorio.ResultadoRegistro;

/** Como a missão terminou. */
public enum StatusMissao {
    /** Todas as ações foram confirmadas pelo drone. */
    CONCLUIDA("CONCLUÍDA", ResultadoRegistro.OK),
    /** A missão nem decolou (conexão, bateria ou validação). */
    RECUSADA("RECUSADA", ResultadoRegistro.RECUSADA),
    /** O percurso começou, mas foi interrompido por uma falha. */
    INTERROMPIDA("INTERROMPIDA", ResultadoRegistro.ERRO);

    private final String rotulo;
    private final ResultadoRegistro resultado;

    StatusMissao(String rotulo, ResultadoRegistro resultado) {
        this.rotulo = rotulo;
        this.resultado = resultado;
    }

    public ResultadoRegistro getResultado() {
        return resultado;
    }

    @Override
    public String toString() {
        return rotulo;
    }
}
