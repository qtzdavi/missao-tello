package tello.app;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.NoSuchElementException;
import java.util.Scanner;

import tello.drone.Drone;
import tello.drone.DroneSimulado;
import tello.drone.DroneTello;
import tello.excecoes.PercursoInvalidoException;
import tello.excecoes.PercursoInvalidoException.Medida;
import tello.missao.Missao;
import tello.missao.PlanejadorMissao;
import tello.missao.StatusMissao;
import tello.relatorio.RelatorioMissao;
import tello.relatorio.ResultadoRegistro;

/**
 * Programa principal. Toda a leitura de teclado acontece ANTES do voo,
 * porque o Tello pousa sozinho após 15 s sem receber comandos.
 */
public class Main {

    /** Maior lado permitido no voo real: ajuste conforme a área definida pelo professor. */
    private static final int LIMITE_VOO_REAL_CM = 500;

    /** Endereço do Tello Virtual (pasta simulador/), que roda neste mesmo computador. */
    private static final String ENDERECO_TELLO_VIRTUAL = "127.0.0.1";

    private static final int BATERIA_SIMULADA_PADRAO = 80;
    private static final long ATRASO_DEMONSTRACAO_MS = 400;
    private static final Path PASTA_RELATORIOS = Paths.get("relatorios");

    private final Scanner entrada = new Scanner(System.in);

    public static void main(String[] args) {
        try {
            new Main().executar();
        } catch (NoSuchElementException e) {
            System.out.println("\nEntrada encerrada. Programa finalizado sem decolar.");
        }
    }

    private void executar() {
        System.out.println("==============================================");
        System.out.println("  Missão de inspeção com o drone Tello");
        System.out.println("==============================================");
        System.out.println("Modo de execução:");
        System.out.println("  1 - Simulado");
        System.out.println("  2 - Tello real");
        System.out.println("  3 - Tello virtual (simulador visual neste computador, via UDP)");
        int modo = lerInteiro("Escolha o modo [1/2/3]: ", 1, 3);

        // A ÚNICA escolha do tipo de drone em todo o programa.
        // Daqui em diante tudo usa só a interface Drone.
        Drone drone;
        PlanejadorMissao planejador;
        String avisoAntesDoVoo;
        if (modo == 1) {
            drone = criarDroneSimulado();
            planejador = new PlanejadorMissao();
            avisoAntesDoVoo = "Modo SIMULADO: nenhum drone real será acionado.";
        } else if (modo == 3) {
            // Mesma classe do drone real, só muda o endereço: o Tello Virtual escuta em 127.0.0.1:8889.
            drone = new DroneTello(ENDERECO_TELLO_VIRTUAL, DroneTello.PORTA_COMANDOS, DroneTello.TIMEOUT_PADRAO_MS);
            planejador = new PlanejadorMissao();
            avisoAntesDoVoo = "Modo TELLO VIRTUAL: abra antes o simulador (abrir_tello_virtual.bat).\n"
                    + "  Os comandos vão por UDP para " + ENDERECO_TELLO_VIRTUAL + ":" + DroneTello.PORTA_COMANDOS
                    + ", exatamente como iriam para o drone.";
        } else {
            drone = new DroneTello();
            planejador = new PlanejadorMissao(LIMITE_VOO_REAL_CM);
            avisoAntesDoVoo = "Modo TELLO REAL. Antes de confirmar:\n"
                    + "  - o computador deve estar conectado ao Wi-Fi TELLO-XXXXXX;\n"
                    + "  - o drone deve estar na marca de origem, em área livre, com supervisão;\n"
                    + "  - o mesmo percurso já deve ter sido validado no simulador.";
        }

        try (drone) {
            RelatorioMissao relatorio = new RelatorioMissao();
            Missao missao = lerPercurso(planejador, relatorio);

            System.out.println();
            System.out.println(missao.descreverPlano());
            System.out.println();
            System.out.println(avisoAntesDoVoo);

            if (!lerSimNao("Confirmar e iniciar a missão? [s/n]: ")) {
                relatorio.registrar("Confirmação do operador", missao.getDescricao(),
                        ResultadoRegistro.RECUSADA, "Operador cancelou antes da decolagem");
                System.out.println("Missão cancelada pelo operador. O drone não decolou.");
                salvar(relatorio);
                return;
            }
            relatorio.registrar("Confirmação do operador", missao.getDescricao(), ResultadoRegistro.OK,
                    "Sem entradas de teclado a partir daqui até o fim do voo");

            System.out.println();
            System.out.println("Executando a missão...");
            relatorio.ecoarEm(System.out);
            StatusMissao status = missao.executar(drone, relatorio);
            relatorio.ecoarEm(null);

            System.out.println();
            System.out.println("Resultado: missão " + status);
            salvar(relatorio);
        }
    }

    // ------------------------------------------------------------------
    // Configuração e leitura do percurso
    // ------------------------------------------------------------------

    private DroneSimulado criarDroneSimulado() {
        int bateria = lerInteiroComPadrao("Bateria inicial do simulador em % [" + BATERIA_SIMULADA_PADRAO + "]: ",
                0, 100, BATERIA_SIMULADA_PADRAO);
        DroneSimulado simulado = new DroneSimulado(bateria, ATRASO_DEMONSTRACAO_MS);

        int avancoSemResposta = lerInteiroComPadrao(
                "Deixar algum avanço sem resposta? Número do avanço (1 a 4) ou 0 para não [0]: ", 0, 4, 0);
        if (avancoSemResposta > 0) {
            simulado.simularSemResposta("forward", avancoSemResposta, DroneSimulado.Falha.COMANDO_PERDIDO);
        }
        return simulado;
    }

    /** Lê as medidas e repete a pergunta só da medida que precisa ser corrigida. */
    private Missao lerPercurso(PlanejadorMissao planejador, RelatorioMissao relatorio) {
        String faixa = " em cm (" + planejador.getLimiteMinimoCm() + " a " + planejador.getLimiteMaximoCm() + "): ";
        int comprimento = lerQualquerInteiro("Comprimento do retângulo" + faixa);
        int largura = lerQualquerInteiro("Largura do retângulo" + faixa);

        while (true) {
            String medidas = comprimento + " x " + largura + " cm";
            try {
                Missao missao = planejador.planejarRetangulo(comprimento, largura);
                relatorio.registrar("Validar percurso", medidas, ResultadoRegistro.OK,
                        "Os dois lados estão dentro do limite");
                return missao;
            } catch (PercursoInvalidoException e) {
                System.out.println("  >> " + e.getMessage());
                relatorio.registrar("Validar percurso", medidas, ResultadoRegistro.RECUSADA, e.getMessage());
                if (e.getMedidasInvalidas().contains(Medida.COMPRIMENTO)) {
                    comprimento = lerQualquerInteiro("Novo comprimento" + faixa);
                }
                if (e.getMedidasInvalidas().contains(Medida.LARGURA)) {
                    largura = lerQualquerInteiro("Nova largura" + faixa);
                }
            }
        }
    }

    private void salvar(RelatorioMissao relatorio) {
        String nome = "missao_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".csv";
        try {
            Path arquivo = relatorio.salvarCsv(PASTA_RELATORIOS.resolve(nome));
            System.out.println("Relatório salvo em: " + arquivo.toAbsolutePath());
        } catch (IOException e) {
            System.out.println("Não foi possível salvar o relatório: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Leitura de teclado
    // ------------------------------------------------------------------

    private int lerQualquerInteiro(String pergunta) {
        while (true) {
            System.out.print(pergunta);
            String texto = entrada.nextLine().trim();
            try {
                return Integer.parseInt(texto);
            } catch (NumberFormatException e) {
                System.out.println("  >> Digite um número inteiro.");
            }
        }
    }

    private int lerInteiro(String pergunta, int minimo, int maximo) {
        while (true) {
            int valor = lerQualquerInteiro(pergunta);
            if (valor >= minimo && valor <= maximo) {
                return valor;
            }
            System.out.println("  >> Digite um valor entre " + minimo + " e " + maximo + ".");
        }
    }

    private int lerInteiroComPadrao(String pergunta, int minimo, int maximo, int padrao) {
        while (true) {
            System.out.print(pergunta);
            String texto = entrada.nextLine().trim();
            if (texto.isEmpty()) {
                return padrao;
            }
            try {
                int valor = Integer.parseInt(texto);
                if (valor >= minimo && valor <= maximo) {
                    return valor;
                }
            } catch (NumberFormatException e) {
                // cai na mensagem abaixo
            }
            System.out.println("  >> Digite um valor entre " + minimo + " e " + maximo + " (ou Enter para " + padrao + ").");
        }
    }

    private boolean lerSimNao(String pergunta) {
        while (true) {
            System.out.print(pergunta);
            String texto = entrada.nextLine().trim().toLowerCase();
            if (texto.equals("s") || texto.equals("sim")) {
                return true;
            }
            if (texto.equals("n") || texto.equals("nao") || texto.equals("não")) {
                return false;
            }
            System.out.println("  >> Responda s ou n.");
        }
    }
}
