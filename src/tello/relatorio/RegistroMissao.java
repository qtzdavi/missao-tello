package tello.relatorio;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/** Uma linha do relatório: horário, ação, parâmetro, resultado e detalhe. Imutável. */
public final class RegistroMissao {

    private static final DateTimeFormatter FORMATO_HORARIO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss.SSS");
    private static final DateTimeFormatter FORMATO_TELA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final LocalDateTime horario;
    private final String acao;
    private final String parametro;
    private final ResultadoRegistro resultado;
    private final String detalhe;

    public RegistroMissao(LocalDateTime horario, String acao, String parametro,
                          ResultadoRegistro resultado, String detalhe) {
        this.horario = Objects.requireNonNull(horario);
        this.acao = Objects.requireNonNull(acao);
        this.parametro = (parametro == null || parametro.isEmpty()) ? "-" : parametro;
        this.resultado = Objects.requireNonNull(resultado);
        this.detalhe = (detalhe == null) ? "" : detalhe;
    }

    public LocalDateTime getHorario() { return horario; }
    public String getAcao() { return acao; }
    public String getParametro() { return parametro; }
    public ResultadoRegistro getResultado() { return resultado; }
    public String getDetalhe() { return detalhe; }

    public String getHorarioFormatado() {
        return FORMATO_HORARIO.format(horario);
    }

    @Override
    public String toString() {
        String texto = String.format("[%s] %-22s %-10s %-15s",
                FORMATO_TELA.format(horario), acao, parametro, resultado);
        return detalhe.isEmpty() ? texto.trim() : texto + " " + detalhe;
    }
}
