package tello.excecoes;

/**
 * O drone respondeu, mas a resposta não foi "ok" (por exemplo "error",
 * "error Motor stop" ou um valor que não pôde ser interpretado).
 * Aqui sabemos que o comando chegou e foi rejeitado.
 */
public class ComandoRecusadoException extends DroneException {

    private static final long serialVersionUID = 1L;

    private final String resposta;

    public ComandoRecusadoException(String comando, String resposta) {
        super(comando, "O drone recusou \"" + comando + "\": resposta \"" + resposta + "\"");
        this.resposta = resposta;
    }

    public String getResposta() {
        return resposta;
    }
}
