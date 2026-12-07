package tello.drone;

import tello.excecoes.ParametroInvalidoException;

/**
 * Limites de parâmetros definidos no Tello SDK User Guide
 * (forward: 20-500 cm; cw: 1-360 graus).
 */
public final class LimitesSdk {

    public static final int DISTANCIA_MINIMA_CM = 20;
    public static final int DISTANCIA_MAXIMA_CM = 500;
    public static final int ANGULO_MINIMO = 1;
    public static final int ANGULO_MAXIMO = 360;

    private LimitesSdk() {
        // classe utilitária: não deve ser instanciada
    }

    public static int validarDistancia(String nomeParametro, int cm) {
        if (cm < DISTANCIA_MINIMA_CM || cm > DISTANCIA_MAXIMA_CM) {
            throw new ParametroInvalidoException(nomeParametro, cm,
                    DISTANCIA_MINIMA_CM, DISTANCIA_MAXIMA_CM, "cm");
        }
        return cm;
    }

    public static int validarAngulo(int graus) {
        if (graus < ANGULO_MINIMO || graus > ANGULO_MAXIMO) {
            throw new ParametroInvalidoException("Ângulo", graus,
                    ANGULO_MINIMO, ANGULO_MAXIMO, "graus");
        }
        return graus;
    }
}
