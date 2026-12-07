package tello.virtual;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.net.SocketException;
import java.util.concurrent.CountDownLatch;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.DefaultCaret;

/**
 * Tello Virtual: um drone de mentira que recebe os comandos do SDK por UDP
 * (127.0.0.1:8889) e mostra o voo na tela.
 *
 * Uso:
 *   1) abra este programa (abrir_tello_virtual.bat / .sh);
 *   2) rode a missão (executar.bat) e escolha o modo 3 - Tello virtual.
 *
 * Sem janela (só texto):  java -cp out tello.virtual.TelloVirtual --sem-janela [--bateria=29]
 *                         [--falha=forward-perdido|forward-sem-confirmacao|land-perdido] [--ocorrencia=2]
 */
public final class TelloVirtual extends JFrame {

    private static final long serialVersionUID = 1L;

    private final transient MotorTelloVirtual motor;
    private final JTextArea log = new JTextArea();

    public static void main(String[] args) throws InterruptedException {
        int bateria = 80;
        int ocorrencia = 2;
        MotorTelloVirtual.Falha falha = MotorTelloVirtual.Falha.NENHUMA;
        boolean semJanela = false;
        for (String arg : args) {
            if (arg.equals("--sem-janela")) {
                semJanela = true;
            } else if (arg.startsWith("--bateria=")) {
                bateria = Integer.parseInt(arg.substring(10));
            } else if (arg.startsWith("--ocorrencia=")) {
                ocorrencia = Integer.parseInt(arg.substring(13));
            } else if (arg.startsWith("--falha=")) {
                falha = MotorTelloVirtual.Falha.valueOf(arg.substring(8).toUpperCase().replace('-', '_'));
            }
        }

        MotorTelloVirtual motor;
        try {
            motor = new MotorTelloVirtual(bateria);
        } catch (SocketException e) {
            String msg = "Não foi possível usar a porta UDP " + MotorTelloVirtual.PORTA
                    + ". Talvez outro Tello Virtual já esteja aberto.\n" + e.getMessage();
            System.err.println(msg);
            if (!semJanela) {
                JOptionPane.showMessageDialog(null, msg, "Tello Virtual", JOptionPane.ERROR_MESSAGE);
            }
            System.exit(1);
            return;
        }

        if (semJanela) {
            motor.adicionarOuvinte(System.out::println);
            motor.iniciar();
            motor.programarFalha(falha, ocorrencia);
            new CountDownLatch(1).await(); // roda até o processo ser encerrado
        } else {
            final int bateriaInicial = bateria;
            final int ocorrenciaInicial = ocorrencia;
            final MotorTelloVirtual.Falha falhaInicial = falha;
            SwingUtilities.invokeLater(() -> {
                TelloVirtual janela = new TelloVirtual(motor, bateriaInicial, falhaInicial, ocorrenciaInicial);
                janela.setVisible(true);
                motor.iniciar();
                motor.programarFalha(falhaInicial, ocorrenciaInicial);
            });
        }
    }

    public TelloVirtual(MotorTelloVirtual motor, int bateria, MotorTelloVirtual.Falha falha, int ocorrencia) {
        super("Tello Virtual  -  UDP 127.0.0.1:" + MotorTelloVirtual.PORTA);
        this.motor = motor;
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // mantém o visual padrão
        }
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(900, 640));
        setSize(1120, 760);
        setLocationByPlatform(true);

        JPanel raiz = new JPanel(new BorderLayout());
        raiz.add(new PainelVoo(motor), BorderLayout.CENTER);
        raiz.add(criarControles(bateria, falha, ocorrencia), BorderLayout.EAST);
        raiz.add(criarLog(), BorderLayout.SOUTH);
        setContentPane(raiz);

        motor.adicionarOuvinte(linha -> SwingUtilities.invokeLater(() -> log.append(linha + "\n")));
    }

    private JPanel criarControles(int bateria, MotorTelloVirtual.Falha falha, int ocorrencia) {
        JPanel painel = new JPanel(new GridBagLayout());
        painel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 1, 0, 0, new Color(0xD1D5DB)),
                BorderFactory.createEmptyBorder(14, 14, 14, 14)));
        painel.setPreferredSize(new Dimension(270, 0));

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 6, 0);

        JLabel titulo = new JLabel("Tello Virtual");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 18f));
        painel.add(titulo, c);
        c.gridy++;
        painel.add(texto("<html>Escutando comandos do SDK em<br><b>127.0.0.1:" + MotorTelloVirtual.PORTA
                + "</b>. Na missão, escolha o modo <b>3 - Tello virtual</b>.</html>"), c);

        c.gridy++;
        c.insets = new Insets(16, 0, 4, 0);
        painel.add(new JLabel("Bateria ao reiniciar (%)"), c);
        JSpinner campoBateria = new JSpinner(new SpinnerNumberModel(bateria, 0, 100, 1));
        c.gridy++;
        c.insets = new Insets(0, 0, 6, 0);
        painel.add(campoBateria, c);

        JButton reiniciar = new JButton("Reiniciar drone na origem");
        reiniciar.addActionListener(e -> motor.reiniciar((Integer) campoBateria.getValue()));
        c.gridy++;
        painel.add(reiniciar, c);

        c.gridy++;
        c.insets = new Insets(18, 0, 4, 0);
        painel.add(new JLabel("Falha programada"), c);
        JComboBox<MotorTelloVirtual.Falha> campoFalha = new JComboBox<>(MotorTelloVirtual.Falha.values());
        campoFalha.setSelectedItem(falha);
        c.gridy++;
        c.insets = new Insets(0, 0, 6, 0);
        painel.add(campoFalha, c);

        c.gridy++;
        c.insets = new Insets(4, 0, 4, 0);
        painel.add(new JLabel("Em qual forward (1º, 2º, ...)"), c);
        JSpinner campoOcorrencia = new JSpinner(new SpinnerNumberModel(ocorrencia, 1, 10, 1));
        c.gridy++;
        c.insets = new Insets(0, 0, 6, 0);
        painel.add(campoOcorrencia, c);

        Runnable aplicarFalha = () -> motor.programarFalha(
                (MotorTelloVirtual.Falha) campoFalha.getSelectedItem(), (Integer) campoOcorrencia.getValue());
        campoFalha.addActionListener(e -> aplicarFalha.run());
        campoOcorrencia.addChangeListener(e -> aplicarFalha.run());

        c.gridy++;
        c.insets = new Insets(18, 0, 0, 0);
        painel.add(texto("<html><b>Como usar</b><br>"
                + "1. Ajuste bateria e falha.<br>"
                + "2. Clique em Reiniciar.<br>"
                + "3. Rode executar.bat e escolha o modo 3.<br><br>"
                + "Como o Tello real, este drone só responde \"ok\" ao terminar cada movimento "
                + "e pousa sozinho após 15 s sem comandos.<br><br>"
                + "A contagem de forward recomeça a cada Reiniciar.</html>"), c);

        c.gridy++;
        c.weighty = 1;
        painel.add(new JLabel(" "), c);
        return painel;
    }

    private JScrollPane criarLog() {
        log.setEditable(false);
        log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        log.setRows(9);
        ((DefaultCaret) log.getCaret()).setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);
        JScrollPane rolagem = new JScrollPane(log);
        rolagem.setBorder(BorderFactory.createTitledBorder("Comandos recebidos (<-) e respostas enviadas (->)"));
        return rolagem;
    }

    private static JLabel texto(String html) {
        JLabel label = new JLabel(html);
        label.setForeground(new Color(0x4B5563));
        return label;
    }
}
