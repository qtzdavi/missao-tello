package tello.acoes;

import tello.drone.Drone;
import tello.drone.LimitesSdk;
import tello.excecoes.DroneException;

/** Gira no sentido horário. O ângulo é validado na criação (1 a 360 graus). */
public class GirarDireita extends AcaoDeVoo {

    private final int graus;

    public GirarDireita(int graus) {
        super("Girar à direita");
        this.graus = LimitesSdk.validarAngulo(graus);
    }

    @Override
    public void executar(Drone drone) throws DroneException {
        drone.girarDireita(graus);
    }

    @Override
    public String getParametro() {
        return graus + "°";
    }
}
