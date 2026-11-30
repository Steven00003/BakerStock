package com.bakerstock.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.repositorio.MovimientoInventarioRepository;

/**
 * Cálculo de solo lectura compartido por el listado, el detalle y las alertas.
 * No es un servicio: recibe los repositorios que ya inyecta cada controlador.
 */
public final class CoberturaStock {

	public static final String MOTIVO_PRODUCCION = "PRODUCCION";
	public static final String SIN_CONSUMO = "Sin consumo reciente";
	private static final BigDecimal DIAS_VENTANA = new BigDecimal("30");

	private CoberturaStock() {
	}

	public static Map<Long, Cobertura> calcular(List<Insumo> insumos, MovimientoInventarioRepository movimientos,
			LocalDate hoy, int diasCritico, int diasAlerta) {
		LocalDateTime desde = hoy.minusDays(29).atStartOfDay();
		LocalDateTime hasta = hoy.plusDays(1).atStartOfDay();

		Map<Long, BigDecimal> consumos = new HashMap<>();
		for (Object[] fila : movimientos.sumConsumoProduccionPorInsumo(
				TipoMovimiento.SALIDA, MOTIVO_PRODUCCION, desde, hasta)) {
			Long id = ((Number) fila[0]).longValue();
			consumos.put(id, new BigDecimal(fila[1].toString()));
		}

		Map<Long, Cobertura> resultado = new LinkedHashMap<>();
		for (Insumo insumo : insumos) {
			BigDecimal total = consumos.getOrDefault(insumo.getId(), BigDecimal.ZERO);
			resultado.put(insumo.getId(), construir(insumo.stockUtilizable(hoy), total, diasCritico, diasAlerta));
		}
		return resultado;
	}

	private static Cobertura construir(BigDecimal stock, BigDecimal totalConsumido, int diasCritico, int diasAlerta) {
		if (totalConsumido.compareTo(BigDecimal.ZERO) <= 0) {
			return new Cobertura(SIN_CONSUMO, "chip--neutro", true, BigDecimal.ZERO);
		}
		BigDecimal dias = stock.multiply(DIAS_VENTANA).divide(totalConsumido, 0, RoundingMode.DOWN);
		String clase = dias.compareTo(BigDecimal.valueOf(diasCritico)) < 0
				? "chip--rojo"
				: (dias.compareTo(BigDecimal.valueOf(diasAlerta)) < 0 ? "chip--ambar" : "chip--verde");
		return new Cobertura("Alcanza para ~" + dias.toPlainString() + " días", clase, false, dias);
	}

	public static class Cobertura {
		private final String texto;
		private final String claseChip;
		private final boolean sinConsumo;
		private final BigDecimal dias;

		public Cobertura(String texto, String claseChip, boolean sinConsumo, BigDecimal dias) {
			this.texto = texto;
			this.claseChip = claseChip;
			this.sinConsumo = sinConsumo;
			this.dias = dias;
		}

		public String getTexto() {
			return texto;
		}

		public String getClaseChip() {
			return claseChip;
		}

		public boolean isSinConsumo() {
			return sinConsumo;
		}

		public BigDecimal getDias() {
			return dias;
		}
	}
}
