package tello.excecoes;

/**
 * O comando foi enviado, mas nenhuma resposta chegou dentro do tempo limite.
 *
 * Há duas possibilidades e o programa não consegue distinguir entre elas:
 *  1) o drone perdeu o comando e não se moveu;
 *  2) o drone executou o movimento, mas a confirmação ("ok") se perdeu.
 * Por isso a ação é registrada como NÃO CONFIRMADA e nunca é repetida
 * automaticamente (repetir um "forward" poderia dobrar a distância voada).
 */
public class SemRespostaException extends ComunicacaoException {

    private static final long serialVersionUID = 1L;

    public SemRespostaException(String comando, String motivo) {
        super(comando, "Sem resposta para \"" + comando + "\" (" + motivo + ")");
    }
}
