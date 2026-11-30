package com.bakerstock.web;

import java.nio.charset.StandardCharsets;
import java.util.List;

public final class CsvExportador {

	private static final String BOM = "\uFEFF";

	private CsvExportador() {
	}

	public static byte[] bytes(String contenido) {
		return (BOM + contenido).getBytes(StandardCharsets.UTF_8);
	}

	public static String fila(List<String> campos) {
		StringBuilder builder = new StringBuilder();
		for (int i = 0; i < campos.size(); i++) {
			if (i > 0) {
				builder.append(',');
			}
			builder.append(celda(campos.get(i)));
		}
		builder.append("\n");
		return builder.toString();
	}

	public static String celda(String valor) {
		if (valor == null) {
			valor = "";
		}
		if (valor.startsWith("=") || valor.startsWith("+") || valor.startsWith("-") || valor.startsWith("@")) {
			valor = "'" + valor;
		}
		if (valor.contains(",") || valor.contains("\"") || valor.contains("\n") || valor.contains("\r")) {
			return "\"" + valor.replace("\"", "\"\"") + "\"";
		}
		return valor;
	}
}