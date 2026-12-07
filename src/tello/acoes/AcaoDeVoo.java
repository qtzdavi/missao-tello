package tello.acoes;

import tello.drone.Drone;
import tello.excecoes.DroneException;

/**
 * Uma etapa do percurso. Cada subclasse sabe executar o próprio movimento
 * sobre QUALQUER drone (real ou simulado).
 *
 * A missão chama apenas acao.executar(drone): quem decide o que acontece
 * é a subclasse (polimorfismo), sem if/switch para identificar classes.
 */
public abstract class AcaoDeVoo {

    private final String nome;

    protected AcaoDeVoo(String nome) {
        this.nome = nome;
    }

    /** Executa a ação; só retorna se o drone confirmar. */
    public abstract void executar(Drone drone) throws DroneException;

    /** Nome da ação para o plano e o relatório (ex.: "Avançar"). */
    public String getNome() {
        return nome;
    }

    /** Parâmetro formatado para o relatório (ex.: "100 cm"). */
    public String getParametro() {
        return "-";
    }

    /** Distância horizontal que a ação percorre. Só o avanço sobrescreve. */
    public int getDistanciaCm() {
        return 0;
    }

    /**
     * Se esta ação falhar, a missão deve tentar um pouso de segurança?
     * Verdadeiro para quase tudo; o próprio Pousar responde falso para que
     * um "land" sem confirmação não seja repetido automaticamente.
     */
    public boolean exigePousoDeSegurancaSeFalhar() {
        return true;
    }

    @Override
    public String toString() {
        String parametro = getParametro();
        return "-".equals(parametro) ? nome : nome + " " + parametro;
    }
}
