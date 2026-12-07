package tello.relatorio;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Histórico da missão: guarda os registros na ordem em que aconteceram
 * e grava tudo em um arquivo .csv (separado por ";", abre direto no Excel).
 */
public class RelatorioMissao {

    private static final String CABECALHO_CSV = "horario;acao;parametro;resultado;detalhe";

    private final List<RegistroMissao> registros = new ArrayList<>();
    private PrintStream eco;

    /** Se definido, cada registro também é mostrado na tela no momento em que acontece. */
    public void ecoarEm(PrintStream saida) {
        this.eco = saida;
    }

    public void registrar(String acao, String parametro, ResultadoRegistro resultado, String detalhe) {
        RegistroMissao registro = new RegistroMissao(LocalDateTime.now(), acao, parametro, resultado, detalhe);
        registros.add(registro);
        if (eco != null) {
            eco.println("  " + registro);
        }
    }

    /** Lista somente leitura dos registros. */
    public List<RegistroMissao> getRegistros() {
        return Collections.unmodifiableList(registros);
    }

    /** Grava o relatório em CSV (UTF-8 com BOM, para o Excel mostrar os acentos). */
    public Path salvarCsv(Path arquivo) throws IOException {
        Path pasta = arquivo.toAbsolutePath().getParent();
        if (pasta != null) {
            Files.createDirectories(pasta);
        }
        try (BufferedWriter saida = Files.newBufferedWriter(arquivo, StandardCharsets.UTF_8)) {
            saida.write('﻿');
            saida.write(CABECALHO_CSV);
            saida.newLine();
            for (RegistroMissao r : registros) {
                saida.write(String.join(";",
                        campo(r.getHorarioFormatado()),
                        campo(r.getAcao()),
                        campo(r.getParametro()),
                        campo(r.getResultado().toString()),
                        campo(r.getDetalhe())));
                saida.newLine();
            }
        }
        return arquivo;
    }

    /** Coloca aspas no campo quando ele contém ";" ou aspas. */
    private static String campo(String valor) {
        if (valor.contains(";") || valor.contains("\"")) {
            return "\"" + valor.replace("\"", "\"\"") + "\"";
        }
        return valor;
    }
}
