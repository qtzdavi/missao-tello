package tello.virtual;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * Mapa visto de cima. A frente inicial do drone aponta para o alto da tela;
 * o eixo x do drone sobe na tela e o eixo y vai para a direita.
 */
public final class PainelVoo extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color FUNDO = new Color(0xF6F7F9);
    private static final Color GRADE = new Color(0xE2E5EA);
    private static final Color GRADE_FORTE = new Color(0xC9CED6);
    private static final Color TEXTO = new Color(0x2B2F36);
    private static final Color TEXTO_SUAVE = new Color(0x6B7280);
    private static final Color TRILHA = new Color(0x2563EB);
    private static final Color ORIGEM = new Color(0xF59E0B);
    private static final Color CORPO = new Color(0x374151);
    private static final Color FRENTE = new Color(0xDC2626);
    private static final Color VOANDO = new Color(0x16A34A);
    private static final Color SOLO = new Color(0x6B7280);

    private final transient MotorTelloVirtual motor;
    private double minX = -60;
    private double maxX = 160;
    private double minY = -60;
    private double maxY = 160;
    private int tamanhoTrilhaAnterior = 1;
    private double anguloHelices;

    public PainelVoo(MotorTelloVirtual motor) {
        this.motor = motor;
        setBackground(FUNDO);
        new Timer(33, e -> {
            anguloHelices += 0.9;
            repaint();
        }).start();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        MotorTelloVirtual.Estado e = motor.estado();
        atualizarLimites(e);

        int w = getWidth();
        int h = getHeight();
        int margem = 40;
        int topoHud = 70;
        double escala = Math.min((w - 2.0 * margem) / (maxY - minY), (h - topoHud - 1.5 * margem) / (maxX - minX));
        double centroTelaX = w / 2.0;
        double centroTelaY = topoHud + (h - topoHud - margem / 2.0) / 2.0;
        double centroY = (minY + maxY) / 2;
        double centroX = (minX + maxX) / 2;
        Projecao p = new Projecao(escala, centroTelaX, centroTelaY, centroX, centroY);

        desenharGrade(g, p, w, h);
        desenharOrigem(g, p);
        desenharTrilha(g, p, e);
        desenharDrone(g, p, e);
        desenharHud(g, e, w);
        desenharEscala(g, escala, h);
        g.dispose();
    }

    // ------------------------------------------------------------------

    private void atualizarLimites(MotorTelloVirtual.Estado e) {
        if (e.trilha.size() < tamanhoTrilhaAnterior) {
            minX = -60;
            maxX = 160;
            minY = -60;
            maxY = 160;
        }
        tamanhoTrilhaAnterior = e.trilha.size();
        for (double[] ponto : e.trilha) {
            incluir(ponto[0], ponto[1]);
        }
        incluir(e.x, e.y);
    }

    private void incluir(double px, double py) {
        double folga = 60;
        minX = Math.min(minX, px - folga);
        maxX = Math.max(maxX, px + folga);
        minY = Math.min(minY, py - folga);
        maxY = Math.max(maxY, py + folga);
    }

    private void desenharGrade(Graphics2D g, Projecao p, int w, int h) {
        double inicioY = Math.floor(p.mundoY(0) / 50) * 50;
        double fimY = Math.ceil(p.mundoY(w) / 50) * 50;
        double inicioX = Math.floor(p.mundoX(h) / 50) * 50;
        double fimX = Math.ceil(p.mundoX(0) / 50) * 50;
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
        for (double my = inicioY; my <= fimY; my += 50) {
            boolean forte = Math.round(my) % 100 == 0;
            g.setColor(forte ? GRADE_FORTE : GRADE);
            int sx = (int) p.telaX(my);
            g.drawLine(sx, 60, sx, h);
            if (forte) {
                g.setColor(TEXTO_SUAVE);
                g.drawString((int) my + "", sx + 3, h - 6);
            }
        }
        for (double mx = inicioX; mx <= fimX; mx += 50) {
            boolean forte = Math.round(mx) % 100 == 0;
            g.setColor(forte ? GRADE_FORTE : GRADE);
            int sy = (int) p.telaY(mx);
            if (sy < 60) {
                continue;
            }
            g.drawLine(0, sy, w, sy);
            if (forte) {
                g.setColor(TEXTO_SUAVE);
                g.drawString((int) mx + "", 4, sy - 3);
            }
        }
    }

    private void desenharOrigem(Graphics2D g, Projecao p) {
        double cx = p.telaX(0);
        double cy = p.telaY(0);
        double raio = Math.max(18, 22 * p.escala);
        g.setColor(new Color(ORIGEM.getRed(), ORIGEM.getGreen(), ORIGEM.getBlue(), 50));
        g.fill(new Ellipse2D.Double(cx - raio, cy - raio, 2 * raio, 2 * raio));
        g.setColor(ORIGEM);
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(cx - raio, cy - raio, 2 * raio, 2 * raio));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        centralizar(g, "H", cx, cy + 5);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        g.setColor(TEXTO_SUAVE);
        g.drawString("origem", (int) (cx - raio), (int) (cy + raio + 14));
    }

    private void desenharTrilha(Graphics2D g, Projecao p, MotorTelloVirtual.Estado e) {
        List<double[]> pontos = e.trilha;
        Path2D caminho = new Path2D.Double();
        caminho.moveTo(p.telaX(pontos.get(0)[1]), p.telaY(pontos.get(0)[0]));
        for (int i = 1; i < pontos.size(); i++) {
            caminho.lineTo(p.telaX(pontos.get(i)[1]), p.telaY(pontos.get(i)[0]));
        }
        caminho.lineTo(p.telaX(e.y), p.telaY(e.x));
        g.setColor(TRILHA);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(caminho);
        for (double[] ponto : pontos) {
            double sx = p.telaX(ponto[1]);
            double sy = p.telaY(ponto[0]);
            g.fill(new Ellipse2D.Double(sx - 4, sy - 4, 8, 8));
        }
    }

    private void desenharDrone(Graphics2D g, Projecao p, MotorTelloVirtual.Estado e) {
        double cx = p.telaX(e.y);
        double cy = p.telaY(e.x);
        double tam = 46 + e.altura / 8; // parece maior quanto mais alto

        if (e.altura > 1) {
            double sombra = tam * 0.9;
            g.setColor(new Color(0, 0, 0, 40));
            g.fill(new Ellipse2D.Double(cx - sombra / 2 + e.altura / 10, cy - sombra / 2 + e.altura / 10,
                    sombra, sombra));
        }

        AffineTransform original = g.getTransform();
        g.translate(cx, cy);
        g.rotate(Math.toRadians(e.rumo));

        double braco = tam * 0.42;
        double raioHelice = tam * 0.22;
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(CORPO);
        g.drawLine((int) -braco, (int) -braco, (int) braco, (int) braco);
        g.drawLine((int) -braco, (int) braco, (int) braco, (int) -braco);

        int[][] cantos = {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
        for (int[] c : cantos) {
            double hx = c[0] * braco;
            double hy = c[1] * braco;
            g.setColor(new Color(255, 255, 255, 220));
            g.fill(new Ellipse2D.Double(hx - raioHelice, hy - raioHelice, 2 * raioHelice, 2 * raioHelice));
            g.setColor(e.emVoo ? VOANDO : SOLO);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new Ellipse2D.Double(hx - raioHelice, hy - raioHelice, 2 * raioHelice, 2 * raioHelice));
            double a = e.emVoo ? anguloHelices * (c[0] * c[1]) : 0.6;
            g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine((int) (hx - Math.cos(a) * raioHelice * 0.85), (int) (hy - Math.sin(a) * raioHelice * 0.85),
                    (int) (hx + Math.cos(a) * raioHelice * 0.85), (int) (hy + Math.sin(a) * raioHelice * 0.85));
        }

        double corpo = tam * 0.42;
        g.setColor(CORPO);
        g.fill(new RoundRectangle2D.Double(-corpo / 2, -corpo / 2, corpo, corpo, 8, 8));
        // A "frente" do drone: seta vermelha
        Path2D seta = new Path2D.Double();
        seta.moveTo(0, -corpo / 2 - 10);
        seta.lineTo(-6, -corpo / 2 + 2);
        seta.lineTo(6, -corpo / 2 + 2);
        seta.closePath();
        g.setColor(FRENTE);
        g.fill(seta);
        g.fill(new Ellipse2D.Double(-3, -corpo / 2 + 3, 6, 6));

        g.setTransform(original);
    }

    private void desenharHud(Graphics2D g, MotorTelloVirtual.Estado e, int w) {
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, 60);
        g.setColor(GRADE_FORTE);
        g.drawLine(0, 60, w, 60);

        int px = 14;
        String estadoVoo = e.emVoo ? "EM VOO" : "NO SOLO";
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
        g.setColor(e.emVoo ? VOANDO : SOLO);
        g.drawString(estadoVoo, px, 24);
        int largura = g.getFontMetrics().stringWidth(estadoVoo);

        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g.setColor(TEXTO);
        g.drawString("  " + e.acaoAtual, px + largura, 24);

        String linha2 = String.format("SDK %s   |   posição (%d, %d) cm   |   altura %d cm   |   rumo %d°   |   "
                        + "percorrido %d cm   |   bateria %d%%",
                e.modoSdk ? "ativo" : "inativo", Math.round(e.x), Math.round(e.y), Math.round(e.altura),
                Math.round(e.rumo) % 360, e.distancia, e.bateria);
        g.setColor(TEXTO_SUAVE);
        g.drawString(linha2, px, 46);

        if (e.emVoo && e.msSemComando > 5_000) {
            String aviso = String.format("sem comandos há %d s (pousa sozinho em 15 s)", e.msSemComando / 1000);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
            g.setColor(new Color(0xB45309));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(aviso, w - fm.stringWidth(aviso) - 14, 24);
        }
    }

    private void desenharEscala(Graphics2D g, double escala, int h) {
        int px = (int) Math.round(50 * escala);
        int x0 = getWidth() - px - 20;
        int y0 = h - 22;
        g.setColor(TEXTO);
        g.setStroke(new BasicStroke(2f));
        g.drawLine(x0, y0, x0 + px, y0);
        g.drawLine(x0, y0 - 4, x0, y0 + 4);
        g.drawLine(x0 + px, y0 - 4, x0 + px, y0 + 4);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        centralizar(g, "50 cm", x0 + px / 2.0, y0 - 6);
        g.setColor(TEXTO_SUAVE);
        g.drawString("↑ frente inicial do drone", 14, 80);
    }

    private static void centralizar(Graphics2D g, String texto, double cx, double baseY) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(texto, (int) (cx - fm.stringWidth(texto) / 2.0), (int) baseY);
    }

    /** Converte coordenadas do mundo (cm) em pixels e vice-versa. */
    private static final class Projecao {
        final double escala;
        final double centroTelaX;
        final double centroTelaY;
        final double centroMundoX;
        final double centroMundoY;

        Projecao(double escala, double centroTelaX, double centroTelaY, double centroMundoX, double centroMundoY) {
            this.escala = escala;
            this.centroTelaX = centroTelaX;
            this.centroTelaY = centroTelaY;
            this.centroMundoX = centroMundoX;
            this.centroMundoY = centroMundoY;
        }

        double telaX(double mundoY) {
            return centroTelaX + (mundoY - centroMundoY) * escala;
        }

        double telaY(double mundoX) {
            return centroTelaY - (mundoX - centroMundoX) * escala;
        }

        double mundoY(double telaX) {
            return centroMundoY + (telaX - centroTelaX) / escala;
        }

        double mundoX(double telaY) {
            return centroMundoX - (telaY - centroTelaY) / escala;
        }
    }
}
