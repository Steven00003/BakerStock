package com.bakerstock.web;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.UnidadBase;

public final class FormatoCantidad {

	private static final Locale LOCALE = new Locale("es", "CO");
	private static final DecimalFormatSymbols SIMBOLOS = DecimalFormatSymbols.getInstance(LOCALE);
	private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private FormatoCantidad() {
	}

	public static String numero(BigDecimal valor) {
		if (valor == null) {
			return "0";
		}
		DecimalFormat formato = new DecimalFormat("#,##0.###", SIMBOLOS);
		formato.setRoundingMode(java.math.RoundingMode.HALF_UP);
		return formato.format(valor.stripTrailingZeros().compareTo(BigDecimal.ZERO) == 0
				? BigDecimal.ZERO
				: valor.stripTrailingZeros());
	}

	public static String unidad(Insumo insumo, BigDecimal cantidad) {
		if (insumo == null || insumo.getUnidadBase() == null) {
			return "unidad";
		}
		return switch (insumo.getUnidadBase()) {
			case G -> "g";
			case ML -> "ml";
			case UNIDAD -> cantidad != null && cantidad.abs().compareTo(BigDecimal.ONE) == 0 ? "unidad" : "unidades";
		};
	}

	public static String conUnidad(BigDecimal valor, Insumo insumo) {
		return numero(valor) + " " + unidad(insumo, valor);
	}

	public static String conUnidadProducto(BigDecimal valor) {
		return numero(valor) + " " + (valor != null && valor.abs().compareTo(BigDecimal.ONE) == 0 ? "unidad" : "unidades");
	}

	public static String fecha(LocalDate fecha) {
		return fecha == null ? "" : fecha.format(FECHA);
	}

	public static String porcentaje(BigDecimal valor) {
		return numero(valor) + " %";
	}
}