package tello.missao;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import tello.acoes.AcaoDeVoo;
import tello.acoes.Avancar;
import tello.acoes.Decolar;
import tello.acoes.GirarDireita;
import tello.acoes.Pousar;
import tello.drone.LimitesSdk;
import tello.excecoes.PercursoInvalidoException;
import tello.excecoes.PercursoInvalidoException.Medida;

/**
 * Monta a missão de inspeção a partir das medidas do retângulo.
 * Valida os dois lados ANTES de criar qualquer ação, então uma medida
 * inválida impede a decolagem.
 */
public class PlanejadorMissao {

    private static final int ANGULO_DO_RETANGULO = 90;

    private final int limiteMaximoCm;

    /** Usa o limite do SDK (500 cm). */
    public PlanejadorMissao() {
        this(LimitesSdk.DISTANCIA_MAXIMA_CM);
    }

    /**
     * @param limiteMaximoCm maior lado permitido (para o voo real, o definido pelo professor)
     */
    public PlanejadorMissao(int limiteMaximoCm) {
        if (limiteMaximoCm < LimitesSdk.DISTANCIA_MINIMA_CM || limiteMaximoCm > LimitesSdk.DISTANCIA_MAXIMA_CM) {
            throw new IllegalArgumentException("O limite máximo deve estar entre "
                    + LimitesSdk.DISTANCIA_MINIMA_CM + " e " + LimitesSdk.DISTANCIA_MAXIMA_CM + " cm");
        }
        this.limiteMaximoCm = limiteMaximoCm;
    }

    public int getLimiteMinimoCm() {
        return LimitesSdk.DISTANCIA_MINIMA_CM;
    }

    public int getLimiteMaximoCm() {
        return limiteMaximoCm;
    }

    public boolean medidaValida(int cm) {
        return cm >= LimitesSdk.DISTANCIA_MINIMA_CM && cm <= limiteMaximoCm;
    }

    /**
     * Sequência: decolar; 2x (avançar comprimento, girar 90°, avançar largura, girar 90°); pousar.
     * Os quatro giros de 90° devolvem o drone à orientação inicial.
     */
    public Missao planejarRetangulo(int comprimentoCm, int larguraCm) throws PercursoInvalidoException {
        Set<Medida> invalidas = EnumSet.noneOf(Medida.class);
        List<String> correcoes = new ArrayList<>();
        if (!medidaValida(comprimentoCm)) {
            invalidas.add(Medida.COMPRIMENTO);
            correcoes.add("o comprimento (" + comprimentoCm + " cm)");
        }
        if (!medidaValida(larguraCm)) {
            invalidas.add(Medida.LARGURA);
            correcoes.add("a largura (" + larguraCm + " cm)");
        }
        if (!invalidas.isEmpty()) {
            throw new PercursoInvalidoException(invalidas, "Corrija " + String.join(" e ", correcoes)
                    + ": cada lado deve ter entre " + LimitesSdk.DISTANCIA_MINIMA_CM
                    + " e " + limiteMaximoCm + " cm. Decolagem bloqueada.");
        }

        List<AcaoDeVoo> acoes = new ArrayList<>();
        acoes.add(new Decolar());
        for (int metade = 1; metade <= 2; metade++) {
            acoes.add(new Avancar(comprimentoCm));
            acoes.add(new GirarDireita(ANGULO_DO_RETANGULO));
            acoes.add(new Avancar(larguraCm));
            acoes.add(new GirarDireita(ANGULO_DO_RETANGULO));
        }
        acoes.add(new Pousar());

        return new Missao("Retângulo " + comprimentoCm + " x " + larguraCm + " cm", acoes);
    }
}
