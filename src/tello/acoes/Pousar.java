package tello.acoes;

import tello.drone.Drone;
import tello.excecoes.DroneException;

/** Pousa o drone. */
public class Pousar extends AcaoDeVoo {

    public Pousar() {
        super("Pousar");
    }

    @Override
    public void executar(Drone drone) throws DroneException {
        drone.pousar();
    }

    /** Se o próprio pouso ficar sem resposta, ele não é reenviado automaticamente. */
    @Override
    public boolean exigePousoDeSegurancaSeFalhar() {
        return false;
    }
}
