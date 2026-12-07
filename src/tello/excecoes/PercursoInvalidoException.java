package tello.excecoes;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * As dimensões do retângulo informadas pelo operador não podem ser voadas.
 * Informa exatamente QUAIS medidas precisam ser corrigidas.
 */
public class PercursoInvalidoException extends Exception {

    private static final long serialVersionUID = 1L;

    /** As duas medidas que o operador informa. */
    public enum Medida {
        COMPRIMENTO("comprimento"),
        LARGURA("largura");

        private final String nome;

        Medida(String nome) { this.nome = nome; }

        @Override
        public String toString() { return nome; }
    }

    private final transient Set<Medida> medidasInvalidas;

    public PercursoInvalidoException(Set<Medida> medidasInvalidas, String mensagem) {
        super(mensagem);
        this.medidasInvalidas = Collections.unmodifiableSet(EnumSet.copyOf(medidasInvalidas));
    }

    public Set<Medida> getMedidasInvalidas() {
        return medidasInvalidas;
    }
}
