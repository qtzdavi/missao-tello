package tello.excecoes;

/**
 * Um parâmetro de movimento está fora do intervalo aceito pelo SDK
 * (ex.: forward só aceita de 20 a 500 cm; cw só aceita de 1 a 360 graus).
 * É lançada na criação da ação, antes de qualquer contato com o drone.
 */
public class ParametroInvalidoException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    private final String parametro;
    private final int valor;
    private final int minimo;
    private final int maximo;

    public ParametroInvalidoException(String parametro, int valor, int minimo, int maximo, String unidade) {
        super(String.format("%s inválido(a): %d %s. O valor deve estar entre %d e %d %s.",
                parametro, valor, unidade, minimo, maximo, unidade));
        this.parametro = parametro;
        this.valor = valor;
        this.minimo = minimo;
        this.maximo = maximo;
    }

    public String getParametro() { return parametro; }
    public int getValor() { return valor; }
    public int getMinimo() { return minimo; }
    public int getMaximo() { return maximo; }
}
