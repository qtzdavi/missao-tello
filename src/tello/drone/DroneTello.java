package tello.drone;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

import tello.excecoes.ComandoRecusadoException;
import tello.excecoes.ComunicacaoException;
import tello.excecoes.DroneException;
import tello.excecoes.SemRespostaException;

/**
 * Drone real: traduz cada operação em um comando de texto do Tello SDK
 * e o envia por UDP para 192.168.10.1, porta 8889.
 *
 * Regras do SDK aplicadas aqui:
 *  - o primeiro comando é "command", que ativa o modo SDK;
 *  - cada comando só é enviado depois que o anterior foi respondido;
 *  - comandos de controle respondem "ok" ou "error";
 *  - "battery?" responde um número de 0 a 100;
 *  - sem comandos por 15 s, o Tello pousa sozinho. Por isso o tempo limite
 *    de espera (10 s) é menor que 15 s: se algo der errado, ainda dá tempo
 *    de mandar o "land".
 */
public class DroneTello implements Drone {

    public static final String IP_PADRAO = "192.168.10.1";
    public static final int PORTA_COMANDOS = 8889;
    public static final int TIMEOUT_PADRAO_MS = 10_000;

    /** "command" não move o drone, então repeti-lo é seguro (ao contrário de "forward"). */
    private static final int TENTATIVAS_CONEXAO = 3;
    private static final int TAMANHO_BUFFER = 1024;

    private final String ip;
    private final int porta;
    private final int timeoutMs;

    private DatagramSocket socket;
    private InetAddress endereco;
    private Integer ultimaBateriaLida;

    public DroneTello() {
        this(IP_PADRAO, PORTA_COMANDOS, TIMEOUT_PADRAO_MS);
    }

    public DroneTello(String ip, int porta, int timeoutMs) {
        if (timeoutMs <= 0) {
            throw new IllegalArgumentException("O tempo limite deve ser positivo");
        }
        this.ip = ip;
        this.porta = porta;
        this.timeoutMs = timeoutMs;
    }

    @Override
    public void conectar() throws DroneException {
        try {
            endereco = InetAddress.getByName(ip);
            if (socket == null || socket.isClosed()) {
                // Porta local livre escolhida pelo sistema: o Tello responde
                // para o mesmo endereço/porta de onde o comando saiu.
                socket = new DatagramSocket();
            }
        } catch (IOException e) {
            throw new ComunicacaoException("command",
                    "Não foi possível abrir o socket UDP: " + e.getMessage(), e);
        }

        SemRespostaException ultimaFalha = null;
        for (int tentativa = 1; tentativa <= TENTATIVAS_CONEXAO; tentativa++) {
            try {
                enviarEsperandoOk("command");
                return;
            } catch (SemRespostaException e) {
                ultimaFalha = e;
            }
        }
        throw ultimaFalha;
    }

    @Override
    public int consultarBateria() throws DroneException {
        String resposta = enviar("battery?");
        try {
            int bateria = Integer.parseInt(resposta.trim());
            ultimaBateriaLida = bateria;
            return bateria;
        } catch (NumberFormatException e) {
            throw new ComandoRecusadoException("battery?", resposta);
        }
    }

    @Override
    public void decolar() throws DroneException {
        enviarEsperandoOk("takeoff");
    }

    @Override
    public void avancar(int cm) throws DroneException {
        LimitesSdk.validarDistancia("Distância", cm);
        enviarEsperandoOk("forward " + cm);
    }

    @Override
    public void girarDireita(int graus) throws DroneException {
        LimitesSdk.validarAngulo(graus);
        enviarEsperandoOk("cw " + graus);
    }

    @Override
    public void pousar() throws DroneException {
        enviarEsperandoOk("land");
    }

    @Override
    public String resumoEstado() {
        String bateria = (ultimaBateriaLida == null) ? "não lida" : ultimaBateriaLida + "%";
        return "Tello: posição não monitorada pelo programa; última bateria lida: " + bateria;
    }

    @Override
    public void close() {
        if (socket != null) {
            socket.close();
        }
    }

    @Override
    public String toString() {
        return "Tello via SDK/UDP (" + ip + ":" + porta + ")";
    }

    // ------------------------------------------------------------------
    // Comunicação UDP
    // ------------------------------------------------------------------

    /** Envia um comando de controle e exige a resposta "ok". */
    private void enviarEsperandoOk(String comando) throws DroneException {
        String resposta = enviar(comando);
        if (!"ok".equalsIgnoreCase(resposta)) {
            throw new ComandoRecusadoException(comando, resposta);
        }
    }

    /** Envia o comando e bloqueia até a resposta chegar ou o tempo acabar. */
    private String enviar(String comando) throws ComunicacaoException {
        if (socket == null || socket.isClosed()) {
            throw new ComunicacaoException(comando, "Drone não conectado: chame conectar() primeiro");
        }
        descartarRespostasAtrasadas();

        byte[] dados = comando.getBytes(StandardCharsets.UTF_8);
        try {
            socket.send(new DatagramPacket(dados, dados.length, endereco, porta));
        } catch (IOException e) {
            throw new ComunicacaoException(comando, "Falha ao enviar por UDP: " + e.getMessage(), e);
        }

        DatagramPacket pacote = new DatagramPacket(new byte[TAMANHO_BUFFER], TAMANHO_BUFFER);
        try {
            socket.setSoTimeout(timeoutMs);
            socket.receive(pacote);
        } catch (SocketTimeoutException e) {
            throw new SemRespostaException(comando, "nada recebido em " + timeoutMs + " ms");
        } catch (IOException e) {
            throw new ComunicacaoException(comando, "Falha ao receber por UDP: " + e.getMessage(), e);
        }
        return new String(pacote.getData(), 0, pacote.getLength(), StandardCharsets.UTF_8).trim();
    }

    /**
     * Se um "ok" chegou atrasado (depois do tempo limite de um comando anterior),
     * ele não pode ser confundido com a resposta do próximo comando.
     * Antes de enviar, esvaziamos o que estiver parado no socket.
     */
    private void descartarRespostasAtrasadas() {
        DatagramPacket descarte = new DatagramPacket(new byte[TAMANHO_BUFFER], TAMANHO_BUFFER);
        try {
            socket.setSoTimeout(1);
            while (true) {
                socket.receive(descarte);
            }
        } catch (IOException e) {
            // SocketTimeoutException: não há mais nada pendente
        }
    }
}
