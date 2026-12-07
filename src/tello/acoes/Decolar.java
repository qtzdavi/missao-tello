package tello.acoes;

import tello.drone.Drone;
import tello.excecoes.DroneException;

/** Decola a partir da marca de origem. */
public class Decolar extends AcaoDeVoo {

    public Decolar() {
        super("Decolar");
    }

    @Override
    public void executar(Drone drone) throws DroneException {
        drone.decolar();
    }
}
