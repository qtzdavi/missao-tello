package tello.missao;

import java.util.List;

import tello.acoes.AcaoDeVoo;
import tello.acoes.Pousar;
import tello.drone.Drone;
import tello.excecoes.ComunicacaoException;
import tello.excecoes.DroneException;
import tello.relatorio.RelatorioMissao;
import tello.relatorio.ResultadoRegistro;

/**
 * Conhece o percurso: guarda a lista ordenada de ações e a executa
 * sobre o drone escolhido, registrando tudo no relatório.
 *
 * Fluxo: conectar, consultar a bateria, verificar o mínimo de 30%,
 * executar as ações na ordem e, se algo falhar, interromper e tentar pousar.
 */
public class Missao {

    /** Regra didática do projeto: bateria mínima para iniciar. */
    public static final int BATERIA_MINIMA = 30;

    private static final String AVISO_NAO_CONFIRMADA =
            ". O drone pode ter perdido o comando ou ter executado o movimento sem confirmar;"
            + " o comando NÃO foi repetido.";

    private final String descricao;
    private final List<AcaoDeVoo> acoes;

    public Missao(String descricao, List<AcaoDeVoo> acoes) {
        if (acoes == null || acoes.isEmpty()) {
            throw new IllegalArgumentException("A missão precisa de pelo menos uma ação");
        }
        this.descricao = descricao;
        this.acoes = List.copyOf(acoes); // cópia imutável: a ordem não pode ser alterada de fora
    }

    public String getDescricao() {
        return descricao;
    }

    public List<AcaoDeVoo> getAcoes() {
        return acoes;
    }

    /** Soma das distâncias de todas as ações (polimorfismo: só o Avancar contribui). */
    public int getDistanciaTotalCm() {
        int total = 0;
        for (AcaoDeVoo acao : acoes) {
            total += acao.getDistanciaCm();
        }
        return total;
    }

    /** Texto do plano para o operador conferir antes da decolagem. */
    public String descreverPlano() {
        StringBuilder plano = new StringBuilder();
        plano.append("Missão: ").append(descricao).append('\n');
        plano.append("  Preparação: conectar (command), consultar a bateria (battery?)")
             .append(" e exigir no mínimo ").append(BATERIA_MINIMA).append("%\n");
        for (int i = 0; i < acoes.size(); i++) {
            plano.append(String.format("  %2d. %s%n", i + 1, acoes.get(i)));
        }
        plano.append("  Encerramento: salvar o relatório\n");
        plano.append("  Distância total planejada: ").append(getDistanciaTotalCm()).append(" cm");
        return plano.toString();
    }

    /**
     * Executa a missão no drone recebido. O drone pode ser real ou simulado:
     * a missão não sabe e não precisa saber qual é.
     */
    public StatusMissao executar(Drone drone, RelatorioMissao relatorio) {
        relatorio.registrar("Iniciar missão", descricao, ResultadoRegistro.INFO, "Drone: " + drone);

        // ---------------- Preparação ----------------
        try {
            drone.conectar();
            relatorio.registrar("Conectar", "command", ResultadoRegistro.OK, "Modo SDK ativado");
        } catch (ComunicacaoException e) {
            relatorio.registrar("Conectar", "command", ResultadoRegistro.NAO_CONFIRMADA, e.getMessage());
            return encerrar(StatusMissao.RECUSADA, "sem conexão com o drone", drone, relatorio);
        } catch (DroneException e) {
            relatorio.registrar("Conectar", "command", ResultadoRegistro.ERRO, e.getMessage());
            return encerrar(StatusMissao.RECUSADA, "o drone recusou o modo SDK", drone, relatorio);
        }

        int bateria;
        try {
            bateria = drone.consultarBateria();
            relatorio.registrar("Consultar bateria", "battery?", ResultadoRegistro.OK, bateria + "%");
        } catch (DroneException e) {
            relatorio.registrar("Consultar bateria", "battery?", ResultadoRegistro.ERRO, e.getMessage());
            return encerrar(StatusMissao.RECUSADA, "bateria desconhecida, decolagem não autorizada",
                    drone, relatorio);
        }

        String regra = "mínimo " + BATERIA_MINIMA + "%";
        if (bateria < BATERIA_MINIMA) {
            String motivo = "Bateria em " + bateria + "%, abaixo do mínimo de " + BATERIA_MINIMA
                    + "%. Decolagem não autorizada.";
            relatorio.registrar("Verificar bateria", regra, ResultadoRegistro.RECUSADA, motivo);
            return encerrar(StatusMissao.RECUSADA, motivo, drone, relatorio);
        }
        relatorio.registrar("Verificar bateria", regra, ResultadoRegistro.OK,
                bateria + "% >= " + BATERIA_MINIMA + "%: missão pode começar");

        // ---------------- Percurso ----------------
        for (int i = 0; i < acoes.size(); i++) {
            AcaoDeVoo acao = acoes.get(i);
            try {
                acao.executar(drone); // polimorfismo: a ação decide o que fazer, o drone decide como
                relatorio.registrar(acao.getNome(), acao.getParametro(), ResultadoRegistro.OK, "");
            } catch (ComunicacaoException e) {
                relatorio.registrar(acao.getNome(), acao.getParametro(),
                        ResultadoRegistro.NAO_CONFIRMADA, e.getMessage() + AVISO_NAO_CONFIRMADA);
                return interromper(i, drone, relatorio);
            } catch (DroneException e) {
                relatorio.registrar(acao.getNome(), acao.getParametro(), ResultadoRegistro.ERRO, e.getMessage());
                return interromper(i, drone, relatorio);
            }
        }

        return encerrar(StatusMissao.CONCLUIDA,
                "todas as ações confirmadas (" + getDistanciaTotalCm() + " cm planejados)", drone, relatorio);
    }

    /** Interrompe o percurso, tenta pousar e registra as ações que não foram enviadas. */
    private StatusMissao interromper(int indiceDaFalha, Drone drone, RelatorioMissao relatorio) {
        AcaoDeVoo acaoQueFalhou = acoes.get(indiceDaFalha);

        if (acaoQueFalhou.exigePousoDeSegurancaSeFalhar()) {
            tentarPousoDeSeguranca(drone, relatorio);
        } else {
            relatorio.registrar("Pouso de segurança", "land", ResultadoRegistro.INFO,
                    "Não reenviado: o próprio pouso ficou sem confirmação. "
                    + "O Tello pousa sozinho após 15 s sem comandos.");
        }

        for (int j = indiceDaFalha + 1; j < acoes.size(); j++) {
            AcaoDeVoo cancelada = acoes.get(j);
            relatorio.registrar(cancelada.getNome(), cancelada.getParametro(), ResultadoRegistro.CANCELADA,
                    "Não enviada: percurso interrompido");
        }

        return encerrar(StatusMissao.INTERROMPIDA, "falha em \"" + acaoQueFalhou + "\" (etapa "
                + (indiceDaFalha + 1) + " de " + acoes.size() + ")", drone, relatorio);
    }

    private void tentarPousoDeSeguranca(Drone drone, RelatorioMissao relatorio) {
        AcaoDeVoo pouso = new Pousar();
        try {
            pouso.executar(drone);
            relatorio.registrar("Pouso de segurança", "land", ResultadoRegistro.OK, "Pouso confirmado pelo drone");
        } catch (ComunicacaoException e) {
            relatorio.registrar("Pouso de segurança", "land", ResultadoRegistro.NAO_CONFIRMADA,
                    "Pouso NÃO confirmado: " + e.getMessage()
                    + ". O Tello pousa sozinho após 15 s sem comandos.");
        } catch (DroneException e) {
            relatorio.registrar("Pouso de segurança", "land", ResultadoRegistro.ERRO,
                    "Pouso recusado: " + e.getMessage());
        }
    }

    private StatusMissao encerrar(StatusMissao status, String motivo, Drone drone, RelatorioMissao relatorio) {
        relatorio.registrar("Estado final", "-", ResultadoRegistro.INFO, drone.resumoEstado());
        relatorio.registrar("Encerrar missão", "-", status.getResultado(), "Missão " + status + ": " + motivo);
        return status;
    }
}
