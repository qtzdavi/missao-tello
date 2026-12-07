package tello.drone;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import tello.excecoes.ComandoRecusadoException;
import tello.excecoes.DroneException;
import tello.excecoes.SemRespostaException;

/**
 * Drone simulado: mantém posição, orientação, bateria e estado de voo.
 *
 * Ele se comporta como o Tello: recusa comandos fora de hora (por exemplo,
 * avançar sem ter decolado) e registra os comandos do SDK que um drone real
 * teria recebido, para conferência nos testes.
 *
 * Sistema de coordenadas: x aponta para a frente na orientação inicial,
 * y aponta para a direita. A orientação é medida em graus no sentido
 * horário (0 = orientação inicial).
 */
public class DroneSimulado implements Drone {

    /** As duas formas de "ficar sem resposta" descritas no enunciado. */
    public enum Falha {
        /** O drone não recebeu o comando: não se move e não responde. */
        COMANDO_PERDIDO,
        /** O drone executou o comando, mas a confirmação se perdeu. */
        CONFIRMACAO_PERDIDA
    }

    /** Ação interna que pode ser recusada pelo drone. */
    @FunctionalInterface
    private interface Efeito {
        void aplicar() throws DroneException;
    }

    private static final int CONSUMO_POR_COMANDO_DE_VOO = 1;

    private final int bateriaInicial;
    private final long atrasoMs;

    private int bateria;
    private boolean conectado;
    private boolean emVoo;
    private double x;
    private double y;
    private int orientacao;
    private int distanciaPercorrida;

    private final List<String> comandosRecebidos = new ArrayList<>();
    private final Map<String, Integer> contagemPorComando = new HashMap<>();

    private final List<FalhaProgramada> falhasProgramadas = new ArrayList<>();

    public DroneSimulado(int bateriaInicial) {
        this(bateriaInicial, 0);
    }

    /**
     * @param bateriaInicial bateria do início do teste (0 a 100)
     * @param atrasoMs pausa por comando, só para a demonstração ficar visível
     */
    public DroneSimulado(int bateriaInicial, long atrasoMs) {
        if (bateriaInicial < 0 || bateriaInicial > 100) {
            throw new IllegalArgumentException("A bateria inicial deve estar entre 0 e 100%");
        }
        if (atrasoMs < 0) {
            throw new IllegalArgumentException("O atraso não pode ser negativo");
        }
        this.bateriaInicial = bateriaInicial;
        this.bateria = bateriaInicial;
        this.atrasoMs = atrasoMs;
    }

    /**
     * Configura o simulador para não responder a um comando.
     * Exemplo: simularSemResposta("forward", 2, Falha.COMANDO_PERDIDO)
     * deixa o segundo avanço sem resposta. Pode ser chamado mais de uma vez.
     */
    public void simularSemResposta(String comandoSdk, int ocorrencia, Falha tipo) {
        falhasProgramadas.add(new FalhaProgramada(comandoSdk, ocorrencia, tipo));
    }

    // ------------------------------------------------------------------
    // Operações da interface Drone
    // ------------------------------------------------------------------

    @Override
    public void conectar() throws DroneException {
        processar("command", () -> conectado = true);
    }

    @Override
    public int consultarBateria() throws DroneException {
        processar("battery?", () -> exigirConectado("battery?"));
        return bateria;
    }

    @Override
    public void decolar() throws DroneException {
        processar("takeoff", () -> {
            exigirConectado("takeoff");
            if (emVoo) {
                throw new ComandoRecusadoException("takeoff", "error (já está em voo)");
            }
            emVoo = true;
            consumirBateria();
        });
    }

    @Override
    public void avancar(int cm) throws DroneException {
        String comando = "forward " + cm;
        processar(comando, () -> {
            exigirEmVoo(comando);
            if (cm < LimitesSdk.DISTANCIA_MINIMA_CM || cm > LimitesSdk.DISTANCIA_MAXIMA_CM) {
                throw new ComandoRecusadoException(comando, "error (distância fora de 20-500 cm)");
            }
            double radianos = Math.toRadians(orientacao);
            x += cm * Math.cos(radianos);
            y += cm * Math.sin(radianos);
            distanciaPercorrida += cm;
            consumirBateria();
        });
    }

    @Override
    public void girarDireita(int graus) throws DroneException {
        String comando = "cw " + graus;
        processar(comando, () -> {
            exigirEmVoo(comando);
            if (graus < LimitesSdk.ANGULO_MINIMO || graus > LimitesSdk.ANGULO_MAXIMO) {
                throw new ComandoRecusadoException(comando, "error (ângulo fora de 1-360)");
            }
            orientacao = (orientacao + graus) % 360;
            consumirBateria();
        });
    }

    @Override
    public void pousar() throws DroneException {
        processar("land", () -> {
            exigirEmVoo("land");
            emVoo = false;
            consumirBateria();
        });
    }

    @Override
    public String resumoEstado() {
        return String.format("Simulador: posição (%d, %d) cm, orientação %d°, %s, %d cm percorridos, bateria %d%%",
                getPosicaoX(), getPosicaoY(), orientacao, emVoo ? "EM VOO" : "no solo",
                distanciaPercorrida, bateria);
    }

    @Override
    public String toString() {
        return "Simulador (bateria inicial " + bateriaInicial + "%)";
    }

    // ------------------------------------------------------------------
    // Consultas usadas nos testes (somente leitura: o estado fica protegido)
    // ------------------------------------------------------------------

    public int getPosicaoX() { return (int) Math.round(x); }
    public int getPosicaoY() { return (int) Math.round(y); }
    public int getOrientacao() { return orientacao; }
    public int getDistanciaPercorrida() { return distanciaPercorrida; }
    public int getBateria() { return bateria; }
    public boolean isEmVoo() { return emVoo; }

    /** Comandos do SDK que um Tello real teria recebido, na ordem. */
    public List<String> getComandosRecebidos() {
        return Collections.unmodifiableList(comandosRecebidos);
    }

    /** Quantas vezes um comando (ex.: "forward") foi recebido. */
    public int contarComandos(String comandoSdk) {
        return contagemPorComando.getOrDefault(comandoSdk, 0);
    }

    // ------------------------------------------------------------------
    // Funcionamento interno
    // ------------------------------------------------------------------

    /**
     * Registra o comando, aplica a falha configurada (se houver) e executa o efeito.
     */
    private void processar(String comando, Efeito efeito) throws DroneException {
        comandosRecebidos.add(comando);
        String nome = comando.split(" ")[0];
        int ocorrencia = contagemPorComando.merge(nome, 1, Integer::sum);
        pausar();

        Falha falha = buscarFalha(nome, ocorrencia);
        if (falha == Falha.COMANDO_PERDIDO) {
            throw new SemRespostaException(comando, "falha simulada: comando perdido");
        }
        efeito.aplicar();
        if (falha == Falha.CONFIRMACAO_PERDIDA) {
            throw new SemRespostaException(comando, "falha simulada: confirmação perdida");
        }
    }

    private Falha buscarFalha(String comandoSdk, int ocorrencia) {
        for (FalhaProgramada f : falhasProgramadas) {
            if (f.comandoSdk.equals(comandoSdk) && f.ocorrencia == ocorrencia) {
                return f.tipo;
            }
        }
        return null;
    }

    /** Uma falha configurada para o teste: qual comando, em qual ocorrência e de que tipo. */
    private static final class FalhaProgramada {
        private final String comandoSdk;
        private final int ocorrencia;
        private final Falha tipo;

        private FalhaProgramada(String comandoSdk, int ocorrencia, Falha tipo) {
            if (ocorrencia < 1) {
                throw new IllegalArgumentException("A ocorrência começa em 1");
            }
            this.comandoSdk = comandoSdk;
            this.ocorrencia = ocorrencia;
            this.tipo = tipo;
        }
    }

    private void exigirConectado(String comando) throws ComandoRecusadoException {
        if (!conectado) {
            throw new ComandoRecusadoException(comando, "error (modo SDK não ativado)");
        }
    }

    private void exigirEmVoo(String comando) throws ComandoRecusadoException {
        exigirConectado(comando);
        if (!emVoo) {
            throw new ComandoRecusadoException(comando, "error (o drone não está em voo)");
        }
    }

    private void consumirBateria() {
        bateria = Math.max(0, bateria - CONSUMO_POR_COMANDO_DE_VOO);
    }

    private void pausar() {
        if (atrasoMs > 0) {
            try {
                Thread.sleep(atrasoMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
