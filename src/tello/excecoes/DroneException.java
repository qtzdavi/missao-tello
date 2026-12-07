package tello.excecoes;

/**
 * Exceção base para qualquer falha ao operar o drone (real ou simulado).
 * É verificada (checked) para obrigar quem chama a decidir o que fazer
 * quando um comando não dá certo.
 */
public class DroneException extends Exception {

    private static final long serialVersionUID = 1L;

    private final String comando;

    public DroneException(String comando, String mensagem) {
        super(mensagem);
        this.comando = comando;
    }

    public DroneException(String comando, String mensagem, Throwable causa) {
        super(mensagem, causa);
        this.comando = comando;
    }

    /** Comando do SDK que estava sendo executado (ex.: "forward 60"). */
    public String getComando() {
        return comando;
    }
}
