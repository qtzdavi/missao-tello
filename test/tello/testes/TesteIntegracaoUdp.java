package tello.testes;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.List;

import tello.drone.DroneTello;
import tello.excecoes.PercursoInvalidoException;
import tello.missao.Missao;
import tello.missao.PlanejadorMissao;
import tello.missao.StatusMissao;
import tello.relatorio.RegistroMissao;
import tello.relatorio.RelatorioMissao;
import tello.relatorio.ResultadoRegistro;

/**
 * Testa a classe DroneTello de verdade (UDP), contra o TelloFalso em 127.0.0.1.
 * Comprova: ativação do modo SDK, envio dos comandos por UDP, espera da resposta,
 * leitura da bateria, tratamento de "error" e de ausência de resposta.
 */
public class TesteIntegracaoUdp {

    private static final int TIMEOUT_TESTE_MS = 800;

    private int verificacoes;
    private int falhas;

    public static void main(String[] args) throws Exception {
        TesteIntegracaoUdp teste = new TesteIntegracaoUdp();
        teste.missaoCompletaPorUdp();
        teste.segundoAvancoSemResposta();
        teste.respostaDeErro();
        teste.respostaAtrasadaDescartada();
        teste.droneDesligado();

        System.out.println();
        System.out.printf("Integração UDP: %d verificações, %d falha(s)%n", teste.verificacoes, teste.falhas);
        System.exit(teste.falhas == 0 ? 0 : 1);
    }

    private void missaoCompletaPorUdp() throws Exception {
        titulo("UDP 1 - Missão completa contra o Tello falso");
        try (TelloFalso falso = new TelloFalso(75);
             DroneTello drone = droneApontandoPara(falso.getPorta())) {
            RelatorioMissao relatorio = new RelatorioMissao();
            StatusMissao status = missao100x60().executar(drone, relatorio);

            verificar(status == StatusMissao.CONCLUIDA, "missão CONCLUÍDA via UDP");
            List<String> esperado = Arrays.asList("command", "battery?", "takeoff",
                    "forward 100", "cw 90", "forward 60", "cw 90",
                    "forward 100", "cw 90", "forward 60", "cw 90", "land");
            verificar(falso.getRecebidos().equals(esperado),
                    "o Tello falso recebeu exatamente os comandos do SDK, na ordem: " + falso.getRecebidos());
            verificar(detalhe(relatorio, "Consultar bateria").equals("75%"),
                    "a resposta \"75\\r\\n\" de battery? foi interpretada como 75%");
        }
    }

    private void segundoAvancoSemResposta() throws Exception {
        titulo("UDP 2 - Segundo forward sem resposta (tempo limite)");
        try (TelloFalso falso = new TelloFalso(80).ignorar("forward", 2);
             DroneTello drone = droneApontandoPara(falso.getPorta())) {
            RelatorioMissao relatorio = new RelatorioMissao();
            StatusMissao status = missao100x60().executar(drone, relatorio);

            verificar(status == StatusMissao.INTERROMPIDA, "missão INTERROMPIDA");
            verificar(resultado(relatorio, "Avançar", "60 cm") == ResultadoRegistro.NAO_CONFIRMADA,
                    "forward 60 registrado como NÃO CONFIRMADO após " + TIMEOUT_TESTE_MS + " ms");
            verificar(falso.contar("forward") == 2, "forward não foi reenviado");
            verificar(resultado(relatorio, "Pouso de segurança", "land") == ResultadoRegistro.OK,
                    "land enviado e confirmado");
        }
    }

    private void respostaDeErro() throws Exception {
        titulo("UDP 3 - Drone responde \"error\" ao takeoff");
        try (TelloFalso falso = new TelloFalso(80).responder("takeoff", "error Motor stop");
             DroneTello drone = droneApontandoPara(falso.getPorta())) {
            RelatorioMissao relatorio = new RelatorioMissao();
            StatusMissao status = missao100x60().executar(drone, relatorio);

            verificar(status == StatusMissao.INTERROMPIDA, "missão INTERROMPIDA");
            verificar(resultado(relatorio, "Decolar", "-") == ResultadoRegistro.ERRO
                    && detalhe(relatorio, "Decolar").contains("error Motor stop"),
                    "a resposta \"error Motor stop\" foi registrada como ERRO");
            verificar(falso.contar("forward") == 0, "nenhum forward foi enviado depois do erro");
        }
    }

    private void respostaAtrasadaDescartada() throws Exception {
        titulo("UDP 4 - Resposta extra não é confundida com a do comando seguinte");
        try (TelloFalso falso = new TelloFalso(64).duplicarRespostaDoCommand();
             DroneTello drone = droneApontandoPara(falso.getPorta())) {
            drone.conectar();
            Thread.sleep(50); // garante que o "ok" duplicado já chegou ao socket
            int bateria = drone.consultarBateria();
            verificar(bateria == 64, "o \"ok\" que sobrou foi descartado e battery? leu 64% (obtido: " + bateria + ")");
        }
    }

    private void droneDesligado() throws Exception {
        titulo("UDP 5 - Ninguém respondendo (drone desligado ou Wi-Fi errado)");
        int portaSemNinguem;
        try (DatagramSocket temporario = new DatagramSocket(0, InetAddress.getLoopbackAddress())) {
            portaSemNinguem = temporario.getLocalPort();
        }
        try (DroneTello drone = new DroneTello("127.0.0.1", portaSemNinguem, 300)) {
            RelatorioMissao relatorio = new RelatorioMissao();
            StatusMissao status = missao100x60().executar(drone, relatorio);

            verificar(status == StatusMissao.RECUSADA, "missão RECUSADA sem decolar");
            verificar(resultado(relatorio, "Conectar", "command") == ResultadoRegistro.NAO_CONFIRMADA,
                    "conexão registrada como NÃO CONFIRMADA: " + detalhe(relatorio, "Conectar"));
        }
    }

    // ------------------------------------------------------------------

    private DroneTello droneApontandoPara(int porta) {
        return new DroneTello("127.0.0.1", porta, TIMEOUT_TESTE_MS);
    }

    private Missao missao100x60() throws PercursoInvalidoException {
        return new PlanejadorMissao().planejarRetangulo(100, 60);
    }

    private ResultadoRegistro resultado(RelatorioMissao relatorio, String acao, String parametro) {
        for (RegistroMissao r : relatorio.getRegistros()) {
            if (r.getAcao().equals(acao) && r.getParametro().equals(parametro)) {
                return r.getResultado();
            }
        }
        return null;
    }

    private String detalhe(RelatorioMissao relatorio, String acao) {
        for (RegistroMissao r : relatorio.getRegistros()) {
            if (r.getAcao().equals(acao)) {
                return r.getDetalhe();
            }
        }
        return "";
    }

    private void verificar(boolean condicao, String descricao) {
        verificacoes++;
        if (!condicao) {
            falhas++;
        }
        System.out.println((condicao ? "  [PASSOU] " : "  [FALHOU] ") + descricao);
    }

    private void titulo(String texto) {
        System.out.println();
        System.out.println("--- " + texto + " ---");
    }
}
