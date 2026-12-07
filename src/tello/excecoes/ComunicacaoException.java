package tello.excecoes;

/**
 * Falha de comunicação com o drone: a mensagem não pôde ser enviada
 * ou a resposta não chegou. Nesse caso NÃO sabemos o que o drone fez.
 */
public class ComunicacaoException extends DroneException {

    private static final long serialVersionUID = 1L;

    public ComunicacaoException(String comando, String mensagem) {
        super(comando, mensagem);
    }

    public ComunicacaoException(String comando, String mensagem, Throwable causa) {
        super(comando, mensagem, causa);
    }
}
