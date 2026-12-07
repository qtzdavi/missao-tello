package tello.drone;

import tello.excecoes.DroneException;

/**
 * Contrato comum ao drone real e ao simulado.
 *
 * A missão conversa só com esta interface. Por isso a mesma missão roda
 * nos dois modos sem nenhum if/switch para descobrir qual drone está em uso
 * (polimorfismo).
 *
 * Cada método só retorna depois que o drone confirmou o comando.
 * Se não houver confirmação, é lançada uma DroneException.
 */
public interface Drone extends AutoCloseable {

    /** Ativa o modo SDK (comando "command"). */
    void conectar() throws DroneException;

    /** Lê a bateria em porcentagem (comando "battery?"). */
    int consultarBateria() throws DroneException;

    /** Decola (comando "takeoff"). */
    void decolar() throws DroneException;

    /** Avança em linha reta (comando "forward x", x de 20 a 500 cm). */
    void avancar(int cm) throws DroneException;

    /** Gira no sentido horário (comando "cw x", x de 1 a 360 graus). */
    void girarDireita(int graus) throws DroneException;

    /** Pousa (comando "land"). */
    void pousar() throws DroneException;

    /** Texto curto com o estado conhecido do drone, usado no relatório. */
    String resumoEstado();

    /** Libera recursos (no Tello real, fecha o socket UDP). */
    @Override
    default void close() {
        // por padrão não há nada para liberar
    }
}
