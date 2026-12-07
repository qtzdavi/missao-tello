package tello.testes;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

import tello.acoes.Avancar;
import tello.drone.Drone;
import tello.drone.DroneSimulado;
import tello.drone.DroneSimulado.Falha;
import tello.excecoes.ParametroInvalidoException;
import tello.excecoes.PercursoInvalidoException;
import tello.excecoes.PercursoInvalidoException.Medida;
import tello.missao.Missao;
import tello.missao.PlanejadorMissao;
import tello.missao.StatusMissao;
import tello.relatorio.RegistroMissao;
import tello.relatorio.RelatorioMissao;
import tello.relatorio.ResultadoRegistro;

/**
 * Os quatro testes de aceitação do enunciado, rodando no simulador.
 * Não depende de biblioteca externa: basta compilar e executar.
 * Cada cenário grava seu relatório em relatorios/testes/.
 */
public class TestesAceitacao {

    private static final Path PASTA = Paths.get("relatorios", "testes");

    private final PlanejadorMissao planejador = new PlanejadorMissao();
    private int verificacoes;
    private int falhas;

    public static void main(String[] args) throws IOException {
        TestesAceitacao testes = new TestesAceitacao();
        testes.cenario1MissaoValida();
        testes.cenario2DistanciaInvalida();
        testes.cenario3LimiteDeBateria();
        testes.cenario4FalhaDuranteOVoo();

        System.out.println();
        System.out.println("==============================================");
        System.out.printf("  %d verificações, %d falha(s)%n", testes.verificacoes, testes.falhas);
        System.out.println(testes.falhas == 0 ? "  TODOS OS CENÁRIOS PASSARAM" : "  HÁ CENÁRIOS COM FALHA");
        System.out.println("  Relatórios em: " + PASTA.toAbsolutePath());
        System.out.println("==============================================");
        System.exit(testes.falhas == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------
    // Cenário 1
    // ------------------------------------------------------------------
    private void cenario1MissaoValida() throws IOException {
        titulo("Cenário 1 - Missão válida: bateria 80%, percurso 100 x 60 cm");
        DroneSimulado drone = new DroneSimulado(80);
        RelatorioMissao relatorio = new RelatorioMissao();

        StatusMissao status = planejarEExecutar(100, 60, drone, relatorio);

        verificar(status == StatusMissao.CONCLUIDA, "missão CONCLUÍDA");
        verificar(drone.getDistanciaPercorrida() == 320,
                "percorreu 320 cm (obtido: " + drone.getDistanciaPercorrida() + " cm)");
        verificar(drone.getPosicaoX() == 0 && drone.getPosicaoY() == 0,
                "voltou à posição inicial (obtido: " + drone.getPosicaoX() + ", " + drone.getPosicaoY() + ")");
        verificar(drone.getOrientacao() == 0,
                "voltou à orientação inicial (obtido: " + drone.getOrientacao() + "°)");
        verificar(!drone.isEmVoo(), "terminou no solo");
        List<String> esperado = Arrays.asList("command", "battery?", "takeoff",
                "forward 100", "cw 90", "forward 60", "cw 90",
                "forward 100", "cw 90", "forward 60", "cw 90", "land");
        verificar(drone.getComandosRecebidos().equals(esperado),
                "recebeu a mesma sequência de comandos que o Tello real receberia");

        mostrarESalvar(relatorio, "cenario1_missao_valida.csv");
    }

    // ------------------------------------------------------------------
    // Cenário 2
    // ------------------------------------------------------------------
    private void cenario2DistanciaInvalida() throws IOException {
        titulo("Cenário 2 - Distância inválida: um lado com 10 cm");
        RelatorioMissao relatorio = new RelatorioMissao();

        DroneSimulado drone1 = new DroneSimulado(80);
        StatusMissao status1 = planejarEExecutar(100, 10, drone1, relatorio);
        verificar(status1 == StatusMissao.RECUSADA, "100 x 10 cm: missão recusada");
        verificar(medidasInvalidas(100, 10).equals(EnumSet.of(Medida.LARGURA)),
                "100 x 10 cm: identificou que a LARGURA precisa ser corrigida");
        verificar(drone1.getComandosRecebidos().isEmpty() && !drone1.isEmVoo(),
                "100 x 10 cm: nenhum comando enviado, o drone não decolou");

        DroneSimulado drone2 = new DroneSimulado(80);
        StatusMissao status2 = planejarEExecutar(10, 60, drone2, relatorio);
        verificar(status2 == StatusMissao.RECUSADA, "10 x 60 cm: missão recusada");
        verificar(medidasInvalidas(10, 60).equals(EnumSet.of(Medida.COMPRIMENTO)),
                "10 x 60 cm: identificou que o COMPRIMENTO precisa ser corrigido");
        verificar(drone2.getComandosRecebidos().isEmpty() && !drone2.isEmVoo(),
                "10 x 60 cm: nenhum comando enviado, o drone não decolou");

        boolean acaoRecusou;
        try {
            new Avancar(10);
            acaoRecusou = false;
        } catch (ParametroInvalidoException e) {
            acaoRecusou = true;
        }
        verificar(acaoRecusou, "a própria ação Avancar não aceita ser criada com 10 cm (encapsulamento)");

        mostrarESalvar(relatorio, "cenario2_distancia_invalida.csv");
    }

    // ------------------------------------------------------------------
    // Cenário 3
    // ------------------------------------------------------------------
    private void cenario3LimiteDeBateria() throws IOException {
        titulo("Cenário 3a - Limite de bateria: 29%");
        DroneSimulado drone29 = new DroneSimulado(29);
        RelatorioMissao relatorio29 = new RelatorioMissao();
        StatusMissao status29 = planejarEExecutar(100, 60, drone29, relatorio29);

        verificar(status29 == StatusMissao.RECUSADA, "missão RECUSADA com 29%");
        RegistroMissao verificacao = buscar(relatorio29, "Verificar bateria");
        verificar(verificacao != null && verificacao.getResultado() == ResultadoRegistro.RECUSADA
                && verificacao.getDetalhe().contains("29%"), "o motivo (29% < 30%) aparece no relatório");
        verificar(drone29.contarComandos("takeoff") == 0 && !drone29.isEmVoo(), "o drone não decolou");
        mostrarESalvar(relatorio29, "cenario3a_bateria_29.csv");

        titulo("Cenário 3b - Limite de bateria: 30%");
        DroneSimulado drone30 = new DroneSimulado(30);
        RelatorioMissao relatorio30 = new RelatorioMissao();
        StatusMissao status30 = planejarEExecutar(100, 60, drone30, relatorio30);

        RegistroMissao verificacao30 = buscar(relatorio30, "Verificar bateria");
        verificar(verificacao30 != null && verificacao30.getResultado() == ResultadoRegistro.OK,
                "com 30% a missão é autorizada");
        verificar(status30 == StatusMissao.CONCLUIDA, "missão válida CONCLUÍDA com 30%");
        mostrarESalvar(relatorio30, "cenario3b_bateria_30.csv");
    }

    // ------------------------------------------------------------------
    // Cenário 4
    // ------------------------------------------------------------------
    private void cenario4FalhaDuranteOVoo() throws IOException {
        titulo("Cenário 4a - Segundo avanço sem resposta (comando perdido)");
        DroneSimulado droneA = new DroneSimulado(80);
        droneA.simularSemResposta("forward", 2, Falha.COMANDO_PERDIDO);
        RelatorioMissao relatorioA = new RelatorioMissao();
        StatusMissao statusA = planejarEExecutar(100, 60, droneA, relatorioA);

        verificarFalhaNoSegundoAvanco(statusA, droneA, relatorioA);
        RegistroMissao pousoA = buscar(relatorioA, "Pouso de segurança");
        verificar(pousoA != null && pousoA.getResultado() == ResultadoRegistro.OK,
                "o relatório registra que o pouso foi CONFIRMADO");
        verificar(!droneA.isEmVoo(), "o drone terminou no solo");
        mostrarESalvar(relatorioA, "cenario4a_sem_resposta_comando_perdido.csv");

        titulo("Cenário 4b - Segundo avanço sem resposta (drone se moveu, confirmação perdida)");
        DroneSimulado droneB = new DroneSimulado(80);
        droneB.simularSemResposta("forward", 2, Falha.CONFIRMACAO_PERDIDA);
        RelatorioMissao relatorioB = new RelatorioMissao();
        StatusMissao statusB = planejarEExecutar(100, 60, droneB, relatorioB);

        verificarFalhaNoSegundoAvanco(statusB, droneB, relatorioB);
        verificar(droneA.getDistanciaPercorrida() == 100 && droneB.getDistanciaPercorrida() == 160,
                "o programa registra a mesma coisa nos dois casos, mas o drone voou 100 cm em 4a e "
                + "160 cm em 4b: por isso o avanço não pode ser repetido às cegas");
        mostrarESalvar(relatorioB, "cenario4b_sem_resposta_confirmacao_perdida.csv");

        titulo("Cenário 4c - Segundo avanço sem resposta e pouso também sem resposta");
        DroneSimulado droneC = new DroneSimulado(80);
        droneC.simularSemResposta("forward", 2, Falha.COMANDO_PERDIDO);
        droneC.simularSemResposta("land", 1, Falha.COMANDO_PERDIDO);
        RelatorioMissao relatorioC = new RelatorioMissao();
        StatusMissao statusC = planejarEExecutar(100, 60, droneC, relatorioC);

        verificarFalhaNoSegundoAvanco(statusC, droneC, relatorioC);
        RegistroMissao pousoC = buscar(relatorioC, "Pouso de segurança");
        verificar(pousoC != null && pousoC.getResultado() == ResultadoRegistro.NAO_CONFIRMADA,
                "o relatório registra que o pouso NÃO foi confirmado");
        verificar(droneC.contarComandos("land") == 1, "o land sem resposta também não é repetido");
        mostrarESalvar(relatorioC, "cenario4c_pouso_sem_resposta.csv");
    }

    private void verificarFalhaNoSegundoAvanco(StatusMissao status, DroneSimulado drone, RelatorioMissao relatorio) {
        verificar(status == StatusMissao.INTERROMPIDA, "missão INTERROMPIDA");
        RegistroMissao segundoAvanco = buscar(relatorio, "Avançar", "60 cm");
        verificar(segundoAvanco != null && segundoAvanco.getResultado() == ResultadoRegistro.NAO_CONFIRMADA,
                "o segundo avanço (60 cm) foi registrado como NÃO CONFIRMADO");
        verificar(drone.contarComandos("forward") == 2, "o avanço NÃO foi repetido automaticamente");
        verificar(drone.contarComandos("cw") == 1, "o percurso foi interrompido logo após a falha");
        long canceladas = relatorio.getRegistros().stream()
                .filter(r -> r.getResultado() == ResultadoRegistro.CANCELADA).count();
        verificar(canceladas == 6, "as 6 ações restantes aparecem como CANCELADAS no relatório");
        List<String> comandos = drone.getComandosRecebidos();
        verificar("land".equals(comandos.get(comandos.size() - 1)), "tentou pousar logo após a falha");
    }

    // ------------------------------------------------------------------
    // Apoio
    // ------------------------------------------------------------------

    /** Mesmo fluxo do programa principal: valida o percurso e só então executa. */
    private StatusMissao planejarEExecutar(int comprimento, int largura, Drone drone, RelatorioMissao relatorio) {
        String medidas = comprimento + " x " + largura + " cm";
        try {
            Missao missao = planejador.planejarRetangulo(comprimento, largura);
            relatorio.registrar("Validar percurso", medidas, ResultadoRegistro.OK, "Os dois lados estão dentro do limite");
            return missao.executar(drone, relatorio);
        } catch (PercursoInvalidoException e) {
            relatorio.registrar("Validar percurso", medidas, ResultadoRegistro.RECUSADA, e.getMessage());
            return StatusMissao.RECUSADA;
        }
    }

    private EnumSet<Medida> medidasInvalidas(int comprimento, int largura) {
        try {
            planejador.planejarRetangulo(comprimento, largura);
            return EnumSet.noneOf(Medida.class);
        } catch (PercursoInvalidoException e) {
            return EnumSet.copyOf(e.getMedidasInvalidas());
        }
    }

    private RegistroMissao buscar(RelatorioMissao relatorio, String acao) {
        return relatorio.getRegistros().stream()
                .filter(r -> r.getAcao().equals(acao)).findFirst().orElse(null);
    }

    private RegistroMissao buscar(RelatorioMissao relatorio, String acao, String parametro) {
        return relatorio.getRegistros().stream()
                .filter(r -> r.getAcao().equals(acao) && r.getParametro().equals(parametro))
                .findFirst().orElse(null);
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

    private void mostrarESalvar(RelatorioMissao relatorio, String nomeArquivo) throws IOException {
        System.out.println("  Relatório:");
        for (RegistroMissao registro : relatorio.getRegistros()) {
            System.out.println("    " + registro);
        }
        Path arquivo = relatorio.salvarCsv(PASTA.resolve(nomeArquivo));
        System.out.println("  Salvo em " + arquivo);
    }
}
