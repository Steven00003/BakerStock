package com.bakerstock.web;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.bakerstock.repositorio.LoteRepository;

/** Cálculos del calendario de vencimientos (MEJ-09). Sin estado ni capa service. */
public final class CalendarioVencimientos {

	public static final String ROJO = "rojo";
	public static final String AMBAR = "ambar";
	public static final String VERDE = "verde";
	public static final String VACIO = "vacio";

	private static final DateTimeFormatter ETIQUETA_DIA = DateTimeFormatter.ofPattern(
			"d 'de' MMMM", Locale.forLanguageTag("es"));
	private static final DateTimeFormatter TEXTO_MES = DateTimeFormatter.ofPattern(
			"MMMM yyyy", Locale.forLanguageTag("es"));
	private static final int SEMANAS = 6;
	private static final int DIAS_PROXIMOS = 3;

	private CalendarioVencimientos() {
	}

	public static YearMonth mes(String parametro, LocalDate hoy) {
		if (parametro == null || parametro.isBlank()) {
			return YearMonth.from(hoy);
		}
		try {
			return YearMonth.parse(parametro.trim());
		} catch (DateTimeParseException excepcion) {
			return YearMonth.from(hoy);
		}
	}

	/** Una sola consulta agregada para todo el mes. */
	public static Map<LocalDate, Long> conteos(LoteRepository repositorio, YearMonth mes) {
		Map<LocalDate, Long> resultado = new LinkedHashMap<>();
		for (Object[] fila : repositorio.contarVencimientosPorDia(mes.atDay(1), mes.atEndOfMonth())) {
			Object[] celdas = fila[0] instanceof Object[] anidado ? anidado : fila;
			LocalDate fecha = (LocalDate) celdas[0];
			long cantidad = ((Number) celdas[1]).longValue();
			resultado.put(fecha, cantidad);
		}
		return resultado;
	}

	public static List<List<Dia>> semanas(YearMonth mes, LocalDate hoy, Map<LocalDate, Long> conteos) {
		LocalDate primera = mes.atDay(1);
		LocalDate inicio = primera.minusDays(primera.getDayOfWeek().getValue() - 1L);
		List<List<Dia>> semanas = new ArrayList<>();
		for (int semana = 0; semana < SEMANAS; semana++) {
			List<Dia> dias = new ArrayList<>();
			for (int dia = 0; dia < 7; dia++) {
				LocalDate fecha = inicio.plusDays(semana * 7L + dia);
				long cantidad = conteos.getOrDefault(fecha, 0L);
				dias.add(new Dia(fecha,
						fecha.getMonthValue() == mes.getMonthValue() && fecha.getYear() == mes.getYear(),
						fecha.equals(hoy),
						cantidad,
						estado(fecha, cantidad, hoy),
						etiqueta(fecha, cantidad)));
			}
			semanas.add(dias);
		}
		return semanas;
	}

	public static Resumen resumen(Map<LocalDate, Long> conteos, LocalDate hoy) {
		long total = 0;
		long vencidos = 0;
		long proximos = 0;
		for (Map.Entry<LocalDate, Long> entrada : conteos.entrySet()) {
			LocalDate fecha = entrada.getKey();
			long cantidad = entrada.getValue();
			total += cantidad;
			if (fecha.isBefore(hoy)) {
				vencidos += cantidad;
			} else if (!fecha.isAfter(hoy.plusDays(DIAS_PROXIMOS))) {
				proximos += cantidad;
			}
		}
		return new Resumen(total, vencidos, proximos);
	}

	public static LocalDate diaSeleccionado(String parametro, YearMonth mes, LocalDate hoy,
			Map<LocalDate, Long> conteos) {
		if (parametro != null && !parametro.isBlank()) {
			try {
				LocalDate elegido = LocalDate.parse(parametro.trim());
				if (YearMonth.from(elegido).equals(mes)) {
					return elegido;
				}
			} catch (DateTimeParseException excepcion) {
				// Un día inválido se trata como si no se hubiera enviado.
			}
		}
		if (YearMonth.from(hoy).equals(mes)) {
			return hoy;
		}
		return conteos.isEmpty() ? mes.atDay(1) : conteos.keySet().iterator().next();
	}

	public static String textoMes(YearMonth mes) {
		String texto = TEXTO_MES.format(mes);
		return texto.substring(0, 1).toUpperCase(Locale.ROOT) + texto.substring(1);
	}

	public static String etiquetaDia(LocalDate fecha) {
		return ETIQUETA_DIA.format(fecha);
	}

	private static String estado(LocalDate fecha, long cantidad, LocalDate hoy) {
		if (cantidad == 0) {
			return VACIO;
		}
		if (fecha.isBefore(hoy)) {
			return ROJO;
		}
		if (!fecha.isAfter(hoy.plusDays(DIAS_PROXIMOS))) {
			return AMBAR;
		}
		return VERDE;
	}

	private static String etiqueta(LocalDate fecha, long cantidad) {
		return etiquetaDia(fecha) + ": " + cantidad + (cantidad == 1 ? " lote" : " lotes");
	}

	public static final class Dia {
		private final LocalDate fecha;
		private final boolean delMes;
		private final boolean hoy;
		private final long cantidad;
		private final String estado;
		private final String etiqueta;

		private Dia(LocalDate fecha, boolean delMes, boolean hoy, long cantidad, String estado, String etiqueta) {
			this.fecha = fecha;
			this.delMes = delMes;
			this.hoy = hoy;
			this.cantidad = cantidad;
			this.estado = estado;
			this.etiqueta = etiqueta;
		}

		public LocalDate getFecha() {
			return fecha;
		}

		public boolean isDelMes() {
			return delMes;
		}

		public boolean isHoy() {
			return hoy;
		}

		public long getCantidad() {
			return cantidad;
		}

		public String getEstado() {
			return estado;
		}

		public String getEtiqueta() {
			return etiqueta;
		}
	}

	public static final class Resumen {
		private final long total;
		private final long vencidos;
		private final long proximos;

		private Resumen(long total, long vencidos, long proximos) {
			this.total = total;
			this.vencidos = vencidos;
			this.proximos = proximos;
		}

		public long getTotal() {
			return total;
		}

		public long getVencidos() {
			return vencidos;
		}

		public long getProximos() {
			return proximos;
		}
	}
}
