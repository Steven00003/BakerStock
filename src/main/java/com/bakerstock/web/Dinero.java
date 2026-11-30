package com.bakerstock.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

import org.springframework.stereotype.Component;

@Component("dinero")
public class Dinero {

	private static final Locale LOCALE = new Locale("es", "CO");
	private static final DecimalFormatSymbols SIMBOLOS = DecimalFormatSymbols.getInstance(LOCALE);

	public String pesos(BigDecimal valor) {
		if (valor == null) {
			return "$0";
		}
		BigDecimal entero = valor.setScale(0, RoundingMode.HALF_UP);
		DecimalFormat formato = new DecimalFormat("#,##0", SIMBOLOS);
		return "$" + formato.format(entero);
	}

	public String costo(BigDecimal valor) {
		if (valor == null) {
			return "-";
		}
		BigDecimal normalizado = valor.stripTrailingZeros();
		if (normalizado.scale() < 0) {
			normalizado = normalizado.setScale(0);
		}
		int escala = Math.min(Math.max(valor.scale(), 0), 2);
		DecimalFormat formato = new DecimalFormat("#,##0.##", SIMBOLOS);
		formato.setMinimumFractionDigits(escala);
		formato.setMaximumFractionDigits(2);
		formato.setRoundingMode(RoundingMode.HALF_UP);
		return formato.format(normalizado) + " COP";
	}

	public String numeroPlano(BigDecimal valor) {
		if (valor == null) {
			return "0";
		}
		return valor.toPlainString();
	}
}