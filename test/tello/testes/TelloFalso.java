package tello.testes;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Servidor UDP que imita as respostas do Tello em 127.0.0.1.
 * Serve para testar a classe DroneTello (envio por UDP e leitura das respostas)
 * sem o drone. Não move nada: apenas responde "ok", a bateria ou "error".
 */
public class TelloFalso implements AutoCloseable {

    private final DatagramSocket socket;
    private final int bateria;
    private final List<String> recebidos = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, Integer> contagem = new HashMap<>();
    private final Map<String, String> respostasEspeciais = new ConcurrentHashMap<>();
    private volatile String comandoIgnorado;
    private volatile int ocorrenciaIgnorada;
    private volatile boolean duplicarRespostaDoCommand;

    public TelloFalso(int bateria) throws SocketException {
        this.bateria = bateria;
        this.socket = new DatagramSocket(0, InetAddress.getLoopbackAddress());
        Thread servidor = new Thread(this::atender, "tello-falso");
        servidor.setDaemon(true);
        servidor.start();
    }

    public int getPorta() {
        return socket.getLocalPort();
    }

    /** Não responde à n-ésima ocorrência do comando (ex.: segundo "forward"). */
    public TelloFalso ignorar(String comando, int ocorrencia) {
        this.comandoIgnorado = comando;
        this.ocorrenciaIgnorada = ocorrencia;
        return this;
    }

    /** Responde algo diferente de "ok" para um comando (ex.: "takeoff" -> "error"). */
    public TelloFalso responder(String comando, String resposta) {
        respostasEspeciais.put(comando, resposta);
        return this;
    }

    /** Envia um "ok" repetido após "command", para testar o descarte de respostas atrasadas. */
    public TelloFalso duplicarRespostaDoCommand() {
        this.duplicarRespostaDoCommand = true;
        return this;
    }

    public List<String> getRecebidos() {
        synchronized (recebidos) {
            return new ArrayList<>(recebidos);
        }
    }

    public int contar(String comando) {
        synchronized (contagem) {
            return contagem.getOrDefault(comando, 0);
        }
    }

    private void atender() {
        byte[] buffer = new byte[1024];
        while (!socket.isClosed()) {
            try {
                DatagramPacket pacote = new DatagramPacket(buffer, buffer.length);
                socket.receive(pacote);
                String comando = new String(pacote.getData(), 0, pacote.getLength(), StandardCharsets.UTF_8).trim();
                recebidos.add(comando);
                String nome = comando.split(" ")[0];
                int ocorrencia;
                synchronized (contagem) {
                    ocorrencia = contagem.merge(nome, 1, Integer::sum);
                }
                if (nome.equals(comandoIgnorado) && ocorrencia == ocorrenciaIgnorada) {
                    continue; // fica em silêncio
                }
                String resposta = respostasEspeciais.getOrDefault(nome,
                        "battery?".equals(nome) ? String.valueOf(bateria) : "ok");
                responder(resposta, pacote);
                if ("command".equals(nome) && duplicarRespostaDoCommand) {
                    responder("ok", pacote);
                }
            } catch (IOException e) {
                return; // socket fechado
            }
        }
    }

    private void responder(String texto, DatagramPacket origem) throws IOException {
        byte[] dados = (texto + "\r\n").getBytes(StandardCharsets.UTF_8);
        socket.send(new DatagramPacket(dados, dados.length, origem.getAddress(), origem.getPort()));
    }

    @Override
    public void close() {
        socket.close();
    }
}
