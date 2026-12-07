package tello.acoes;

import tello.drone.Drone;
import tello.drone.LimitesSdk;
import tello.excecoes.DroneException;

/** Avança em linha reta. A distância é validada na criação (20 a 500 cm). */
public class Avancar extends AcaoDeVoo {

    private final int distanciaCm;

    public Avancar(int distanciaCm) {
        super("Avançar");
        this.distanciaCm = LimitesSdk.validarDistancia("Distância", distanciaCm);
    }

    @Override
    public void executar(Drone drone) throws DroneException {
        drone.avancar(distanciaCm);
    }

    @Override
    public String getParametro() {
        return distanciaCm + " cm";
    }

    @Override
    public int getDistanciaCm() {
        return distanciaCm;
    }
}
