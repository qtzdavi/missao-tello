package tello.virtual;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * "Cérebro" do Tello Virtual: escuta comandos do SDK por UDP em 127.0.0.1:8889,
 * movimenta um drone imaginário no tempo real e responde como o Tello
 * ("ok", "error", número da bateria...). Só responde quando o movimento termina,
 * igual ao drone de verdade.
 *
 * Também imita a regra de segurança do SDK: em voo, sem comandos por 15 s, pousa sozinho.
 */
public class MotorTelloVirtual {

    public static final int PORTA = 8889;

    /** Velocidades da animação (próximas às do Tello). */
    private static final double VELOCIDADE_CM_S = 80;
    private static final double GIRO_GRAUS_S = 90;
    private static final double SUBIDA_CM_S = 50;
    private static final int ALTURA_DECOLAGEM_CM = 80;
    private static final int PASSO_MS = 30;
    private static final long POUSO_AUTOMATICO_MS = 15_000;

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** Falhas que podem ser programadas para a demonstração. */
    public enum Falha {
        NENHUMA("Nenhuma"),
        FORWARD_PERDIDO("forward sem resposta (comando perdido)"),
        FORWARD_SEM_CONFIRMACAO("forward sem resposta (executa e não confirma)"),
        LAND_PERDIDO("land sem resposta (comando perdido)");

        private final String descricao;

        Falha(String descricao) {
            this.descricao = descricao;
        }

        @Override
        public String toString() {
            return descricao;
        }
    }

    /** Foto do estado num instante, para desenhar na tela sem travar o motor. */
    public static final class Estado {
        public final boolean modoSdk;
        public final boolean emVoo;
        public final double x;
        public final double y;
        public final double altura;
        public final double rumo;
        public final int bateria;
        public final int distancia;
        public final List<double[]> trilha;
        public final String acaoAtual;
        public final long msSemComando;

        private Estado(MotorTelloVirtual m) {
            modoSdk = m.modoSdk;
            emVoo = m.emVoo;
            x = m.x;
            y = m.y;
            altura = m.altura;
            rumo = m.rumo;
            bateria = m.bateria;
            distancia = m.distancia;
            trilha = Collections.unmodifiableList(new ArrayList<>(m.trilha));
            acaoAtual = m.acaoAtual;
            msSemComando = m.emVoo ? System.currentTimeMillis() - m.ultimoComandoMs : 0;
        }
    }

    private final DatagramSocket socket;
    private final ExecutorService fila = Executors.newSingleThreadExecutor(r -> daemon(r, "tello-virtual-fila"));
    private final ScheduledExecutorService relogio =
            Executors.newSingleThreadScheduledExecutor(r -> daemon(r, "tello-virtual-relogio"));
    private final List<Consumer<String>> ouvintes = new CopyOnWriteArrayList<>();

    // Estado (protegido por "this")
    private boolean modoSdk;
    private boolean emVoo;
    private double x;
    private double y;
    private double altura;
    private double rumo;
    private int bateria;
    private int distancia;
    private final List<double[]> trilha = new ArrayList<>();
    private String acaoAtual = "Aguardando \"command\"";
    private long ultimoComandoMs = System.currentTimeMillis();
    private final Map<String, Integer> contagem = new HashMap<>();

    private volatile Falha falha = Falha.NENHUMA;
    private volatile int ocorrenciaFalha = 2;

    public MotorTelloVirtual(int bateriaInicial) throws SocketException {
        this.bateria = bateriaInicial;
        this.socket = new DatagramSocket(new InetSocketAddress(InetAddress.getLoopbackAddress(), PORTA));
        trilha.add(new double[] {0, 0});
    }

    public void adicionarOuvinte(Consumer<String> ouvinte) {
        ouvintes.add(ouvinte);
    }

    public void iniciar() {
        Thread receptor = new Thread(this::receber, "tello-virtual-udp");
        receptor.setDaemon(true);
        receptor.start();
        relogio.scheduleAtFixedRate(() -> fila.submit(this::verificarPousoAutomatico), 500, 500, TimeUnit.MILLISECONDS);
        log("Tello Virtual escutando UDP em 127.0.0.1:" + PORTA + " (bateria " + bateria + "%)");
    }

    public void programarFalha(Falha novaFalha, int ocorrencia) {
        this.falha = novaFalha;
        this.ocorrenciaFalha = Math.max(1, ocorrencia);
        log(novaFalha == Falha.NENHUMA ? "Falha programada: nenhuma"
                : "Falha programada: " + novaFalha + descreverOcorrencia(novaFalha, ocorrencia));
    }

    /** Volta o drone para a origem, no solo, com a bateria informada. */
    public void reiniciar(int novaBateria) {
        fila.submit(() -> {
            synchronized (this) {
                modoSdk = false;
                emVoo = false;
                x = 0;
                y = 0;
                altura = 0;
                rumo = 0;
                distancia = 0;
                bateria = novaBateria;
                trilha.clear();
                trilha.add(new double[] {0, 0});
                contagem.clear();
                acaoAtual = "Aguardando \"command\"";
            }
            log("Drone reiniciado na origem, bateria " + novaBateria + "%");
        });
    }

    public synchronized Estado estado() {
        return new Estado(this);
    }

    // ------------------------------------------------------------------
    // Rede
    // ------------------------------------------------------------------

    private void receber() {
        byte[] buffer = new byte[1024];
        while (!socket.isClosed()) {
            try {
                DatagramPacket pacote = new DatagramPacket(buffer, buffer.length);
                socket.receive(pacote);
                String comando = new String(pacote.getData(), 0, pacote.getLength(), StandardCharsets.UTF_8).trim();
                InetAddress origem = pacote.getAddress();
                int porta = pacote.getPort();
                fila.submit(() -> processar(comando, origem, porta));
            } catch (IOException e) {
                return;
            }
        }
    }

    private void responder(String texto, InetAddress origem, int porta) {
        byte[] dados = texto.getBytes(StandardCharsets.UTF_8);
        try {
            socket.send(new DatagramPacket(dados, dados.length, origem, porta));
        } catch (IOException e) {
            log("Erro ao responder: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Interpretação dos comandos
    // ------------------------------------------------------------------

    private void processar(String comando, InetAddress origem, int porta) {
        String[] partes = comando.toLowerCase().split("\\s+");
        String nome = partes[0];
        int ocorrencia;
        synchronized (this) {
            ocorrencia = contagem.merge(nome, 1, Integer::sum);
        }
        log("<- " + comando);

        Falha f = falha;
        boolean alvo = (f == Falha.FORWARD_PERDIDO || f == Falha.FORWARD_SEM_CONFIRMACAO)
                ? nome.equals("forward") && ocorrencia == ocorrenciaFalha
                : f == Falha.LAND_PERDIDO && nome.equals("land") && ocorrencia == 1;

        if (alvo && f != Falha.FORWARD_SEM_CONFIRMACAO) {
            log("   [falha programada] comando perdido: o drone não se mexe e não responde");
            return;
        }
        synchronized (this) {
            ultimoComandoMs = System.currentTimeMillis();
        }

        String resposta = executar(nome, partes);

        if (alvo) {
            log("   [falha programada] o drone executou, mas a resposta \"" + resposta + "\" se perdeu");
            return;
        }
        responder(resposta, origem, porta);
        log("-> " + resposta);
    }

    private String executar(String nome, String[] partes) {
        if (nome.equals("command")) {
            synchronized (this) {
                modoSdk = true;
                acaoAtual = "Modo SDK ativo";
            }
            return "ok";
        }
        synchronized (this) {
            if (!modoSdk) {
                return "error";
            }
        }
        switch (nome) {
            case "battery?":
                synchronized (this) {
                    return String.valueOf(bateria);
                }
            case "speed?":
                return String.valueOf((int) VELOCIDADE_CM_S);
            case "sdk?":
                return "20";
            case "takeoff":
                return decolar();
            case "land":
                return pousar("Pousando");
            case "emergency":
                synchronized (this) {
                    emVoo = false;
                    altura = 0;
                    acaoAtual = "EMERGÊNCIA: motores desligados";
                }
                return "ok";
            case "stop":
                return "ok";
            case "forward":
                return deslocar(partes, 0);
            case "back":
                return deslocar(partes, 180);
            case "right":
                return deslocar(partes, 90);
            case "left":
                return deslocar(partes, -90);
            case "up":
                return mudarAltura(partes, +1);
            case "down":
                return mudarAltura(partes, -1);
            case "cw":
                return girar(partes, +1);
            case "ccw":
                return girar(partes, -1);
            default:
                return "unknown command: " + nome;
        }
    }

    private String decolar() {
        synchronized (this) {
            if (emVoo) {
                return "error";
            }
            emVoo = true;
            acaoAtual = "Decolando";
        }
        animarAltura(ALTURA_DECOLAGEM_CM);
        consumirBateria();
        definirAcao("Pairando");
        return "ok";
    }

    private String pousar(String descricao) {
        synchronized (this) {
            if (!emVoo) {
                return "error";
            }
            acaoAtual = descricao;
        }
        animarAltura(0);
        synchronized (this) {
            emVoo = false;
            acaoAtual = "No solo";
        }
        consumirBateria();
        return "ok";
    }

    private String deslocar(String[] partes, double anguloRelativo) {
        Integer cm = argumento(partes, 20, 500);
        if (cm == null || !estaEmVoo()) {
            return "error";
        }
        definirAcao(partes[0] + " " + cm + " cm");
        double inicioX;
        double inicioY;
        double rad;
        synchronized (this) {
            inicioX = x;
            inicioY = y;
            rad = Math.toRadians(rumo + anguloRelativo);
        }
        double destinoX = inicioX + cm * Math.cos(rad);
        double destinoY = inicioY + cm * Math.sin(rad);
        int passos = Math.max(1, (int) (cm / VELOCIDADE_CM_S * 1000 / PASSO_MS));
        for (int i = 1; i <= passos; i++) {
            double t = (double) i / passos;
            synchronized (this) {
                x = inicioX + (destinoX - inicioX) * t;
                y = inicioY + (destinoY - inicioY) * t;
            }
            dormir(PASSO_MS);
        }
        synchronized (this) {
            x = arredondar(destinoX);
            y = arredondar(destinoY);
            trilha.add(new double[] {x, y});
            distancia += cm;
        }
        consumirBateria();
        definirAcao("Pairando");
        return "ok";
    }

    private String mudarAltura(String[] partes, int sentido) {
        Integer cm = argumento(partes, 20, 500);
        if (cm == null || !estaEmVoo()) {
            return "error";
        }
        definirAcao(partes[0] + " " + cm + " cm");
        double alvo;
        synchronized (this) {
            alvo = Math.max(20, altura + sentido * cm);
        }
        animarAltura(alvo);
        consumirBateria();
        definirAcao("Pairando");
        return "ok";
    }

    private String girar(String[] partes, int sentido) {
        Integer graus = argumento(partes, 1, 360);
        if (graus == null || !estaEmVoo()) {
            return "error";
        }
        definirAcao(partes[0] + " " + graus + "°");
        double inicio;
        synchronized (this) {
            inicio = rumo;
        }
        int passos = Math.max(1, (int) (graus / GIRO_GRAUS_S * 1000 / PASSO_MS));
        for (int i = 1; i <= passos; i++) {
            double t = (double) i / passos;
            synchronized (this) {
                rumo = normalizar(inicio + sentido * graus * t);
            }
            dormir(PASSO_MS);
        }
        synchronized (this) {
            rumo = normalizar(Math.round(inicio + sentido * graus));
        }
        consumirBateria();
        definirAcao("Pairando");
        return "ok";
    }

    private void verificarPousoAutomatico() {
        boolean deveRecolher;
        synchronized (this) {
            deveRecolher = emVoo && System.currentTimeMillis() - ultimoComandoMs > POUSO_AUTOMATICO_MS;
        }
        if (deveRecolher) {
            log("!! 15 s sem comandos: pouso automático (regra de segurança do SDK)");
            pousar("Pouso automático (15 s sem comandos)");
            log("!! Pouso automático concluído");
        }
    }

    // ------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------

    private void animarAltura(double alvo) {
        double inicio;
        synchronized (this) {
            inicio = altura;
        }
        double variacao = Math.abs(alvo - inicio);
        int passos = Math.max(1, (int) (variacao / SUBIDA_CM_S * 1000 / PASSO_MS));
        for (int i = 1; i <= passos; i++) {
            double t = (double) i / passos;
            synchronized (this) {
                altura = inicio + (alvo - inicio) * t;
            }
            dormir(PASSO_MS);
        }
    }

    private static Integer argumento(String[] partes, int minimo, int maximo) {
        if (partes.length < 2) {
            return null;
        }
        try {
            int valor = Integer.parseInt(partes[1]);
            return (valor >= minimo && valor <= maximo) ? valor : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private synchronized boolean estaEmVoo() {
        return emVoo;
    }

    private synchronized void definirAcao(String acao) {
        acaoAtual = acao;
    }

    private synchronized void consumirBateria() {
        bateria = Math.max(0, bateria - 1);
    }

    private static double normalizar(double graus) {
        double r = graus % 360;
        return r < 0 ? r + 360 : r;
    }

    private static double arredondar(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private static String descreverOcorrencia(Falha f, int ocorrencia) {
        return f == Falha.LAND_PERDIDO ? "" : " (no " + ocorrencia + "º forward)";
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Thread daemon(Runnable r, String nome) {
        Thread t = new Thread(r, nome);
        t.setDaemon(true);
        return t;
    }

    private void log(String texto) {
        String linha = LocalTime.now().format(HORA) + "  " + texto;
        for (Consumer<String> ouvinte : ouvintes) {
            ouvinte.accept(linha);
        }
    }
}
